#!/usr/bin/env python3
"""Boot a real Fabric server with the freshly built postbox jar and run scripted checks.

The unit tests cover postage math, the config sanitizer and the mail-store file handling; this
answers "does the jar actually load and work on a real server of this Minecraft version". No bots
and no client: every check goes in through the server console, the config/ files postbox reads and
writes, and the server's own answers. Standard library only. (Adapted from k33bz/pathways.)

Boot 1, fresh world, with a config/postbox.json and a config/postbox_mail.json written beforehand
(the store as 0.1.x left it, with one letter each to two pen pals, already due, from players who are
offline):
  boot      postbox logs its init line, the BlockItem mixin applies (bootstrap), the server is Done
  config    out-of-range values in the file come back clamped (maxQueued -5 -> 1); a pen pal with an
            unusable name is ignored with a log line and stays in the file
  achievements  both shipped advancements are loaded by this version
  pen pal   Castle answers once: a parcel from Castle with the emerald, in that player's queue; the
            achievement is noted for when they are back. The second pen pal's letter is handed to an
            outside program as a file; the answer in the outbox is delivered with the gifts from OUR
            config although it asks for others and for another recipient, and a second answer to the
            same letter is dropped
  commands  /mail and /postbox answer (players only, from the console)
  outbox    a spool request with a valid UUID is ingested and lands in the recipient's queue as a
            written book carrying the text (ItemStack codec + book components on this version);
            one with a malformed UUID is dropped without crashing the tick; one carrying
            title + pages becomes a book with exactly those pages; with the recipient's queue full
            (maxQueued is 1 here) a text is dropped and a parcel is still delivered
  lost mail a slain wandering trader drops the Lost Mail bundle (traderMailChance 1.0 here)
  couriers  a leftover express courier (no scene running) is removed when it loads
Boot 2, same world, after garbage was written over config/postbox_mail.json:
  store     the server still starts, the damaged store is kept as postbox_mail.json.corrupt-*
            byte for byte, and a fresh store is materialized

Placing a mailbox, the send dialog and the inbox GUI need a player; that stays with the mineflayer
harness. Which Minecraft: the newest stable release of this line. Writes
build/server-test/versions.json for the README badges and a Markdown summary to
$GITHUB_STEP_SUMMARY. Exit code 0 = every check passed.

Usage: python3 scripts/server_test.py [--jar build/libs/x.jar] [--workdir build/server-test]
"""
import argparse
import glob
import hashlib
import json
import os
import queue
import re
import shutil
import subprocess
import sys
import threading
import time
import urllib.parse
import urllib.request
import uuid

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
UA = {"User-Agent": "k33bz/postbox server-test (github actions)"}

# Log lines that mean the mod (or the server) failed.
FATAL = re.compile(
    r"Mixin apply failed|InvalidInjectionException|InvalidMixinException|MixinApplyError"
    r"|Critical injection failure|Exception ticking world|Encountered an unexpected exception"
    r"|Could not execute entrypoint|Error executing task|Unbound values in registry"
    r"|Failed to load registries|Error generating chunk|Exception in server tick loop")

INIT = r"\[postbox\] v\S+ initialized"
GARBAGE = '{"boxes": [{"id": "ci", "owner": '   # a store cut off mid-write

# Two players who wrote to a pen pal and left before their letter arrived (see seed_config)
ALICE, BOB = str(uuid.uuid4()), str(uuid.uuid4())


# ---------------------------------------------------------------- downloads

def http_json(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
        return json.load(r)


def download(url, dest):
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=300) as r, \
            open(dest, "wb") as f:
        shutil.copyfileobj(r, f)


def props():
    out = {}
    with open(os.path.join(ROOT, "gradle.properties")) as f:
        for line in f:
            line = line.strip()
            if line and not line.startswith("#") and "=" in line:
                k, v = line.split("=", 1)
                out[k.strip()] = v.strip()
    return out


def modrinth_file(project, mc, want_version=None):
    """Primary file of a Modrinth project's Fabric build for `mc` (exact version if given)."""
    q = urllib.parse.urlencode({"game_versions": json.dumps([mc]), "loaders": json.dumps(["fabric"])})
    versions = http_json(f"https://api.modrinth.com/v2/project/{project}/version?{q}")
    if not versions:
        return None
    pick = next((v for v in versions if v["version_number"] == want_version), None) if want_version else None
    pick = pick or versions[0]
    f = next((x for x in pick["files"] if x.get("primary")), pick["files"][0])
    return pick["version_number"], f["url"], f["filename"]


# ---------------------------------------------------------------- server process

class Server:
    def __init__(self, workdir):
        self.workdir = workdir
        self.lines = queue.Queue()
        self.log = []
        self.fatal = []
        self.proc = None

    def start(self):
        self.proc = subprocess.Popen(
            ["java", "-Xms1G", "-Xmx2G", "-jar", "fabric-server-launch.jar", "nogui"],
            cwd=self.workdir, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, text=True, bufsize=1)
        threading.Thread(target=self._pump, daemon=True).start()

    def _pump(self):
        for line in self.proc.stdout:
            line = line.rstrip("\n")
            self.log.append(line)
            if FATAL.search(line):
                self.fatal.append(line)
            self.lines.put(line)
        self.lines.put(None)  # process ended

    def send(self, cmd):
        self.proc.stdin.write(cmd + "\n")
        self.proc.stdin.flush()

    def wait_for(self, pattern, timeout):
        """Next line matching `pattern` (regex) within `timeout` s, else None."""
        rx = re.compile(pattern)
        end = time.time() + timeout
        while time.time() < end:
            try:
                line = self.lines.get(timeout=max(0.05, end - time.time()))
            except queue.Empty:
                break
            if line is None:
                return None
            if rx.search(line):
                return line
        return None

    def drain(self):
        while True:
            try:
                self.lines.get_nowait()
            except queue.Empty:
                return

    def test(self, cmd):
        """Run an `execute if ...` command; True = passed, False = failed, None = no answer."""
        self.drain()
        self.send(cmd)
        line = self.wait_for(r"Test (passed|failed)", 10)
        if line is None:
            return None
        return "Test passed" in line

    def poll(self, cmd, want, timeout):
        """Repeat `cmd` until it answers `want` or `timeout` s pass. Returns the last answer."""
        end = time.time() + timeout
        got = None
        while time.time() < end:
            got = self.test(cmd)
            if got == want:
                return got
            time.sleep(1)
        return got

    def alive(self):
        self.drain()
        self.send("list")
        return self.wait_for(r"There are \d+ of a max", 15) is not None

    def stop(self):
        if self.proc and self.proc.poll() is None:
            try:
                self.send("stop")
                self.proc.wait(timeout=60)
            except Exception:
                self.proc.kill()



def test_minecraft(line):
    """Newest stable release of this Minecraft line: '26.1' -> '26.1.2' when that exists."""
    stable = [v["version"] for v in http_json("https://meta.fabricmc.net/v2/versions/game") if v["stable"]]
    same = [v for v in stable if v == line or v.startswith(line + ".")]
    return same[0] if same else line   # meta lists newest first


# What the server test actually booted with, for scripts/publish_badges.py (and humans).
TESTED = {}


def setup(workdir, jars, p, mc):
    """Fresh server dir with fabric loader, the newest fabric-api for `mc`, and `jars`."""
    shutil.rmtree(workdir, ignore_errors=True)
    os.makedirs(os.path.join(workdir, "mods"), exist_ok=True)
    installer = next(i["version"] for i in http_json("https://meta.fabricmc.net/v2/versions/installer") if i["stable"])
    download(f"https://meta.fabricmc.net/v2/versions/loader/{mc}/{p['loader_version']}/{installer}/server/jar",
             os.path.join(workdir, "fabric-server-launch.jar"))
    # The newest fabric-api for this Minecraft version, as a real server would run, not the pin.
    api = modrinth_file("fabric-api", mc)
    if api is None:
        raise SystemExit(f"no fabric-api build on Modrinth for {mc}")
    download(api[1], os.path.join(workdir, "mods", api[2]))
    TESTED["fabric_api_tested"] = api[0]
    for jar in jars:
        shutil.copy(jar, os.path.join(workdir, "mods", os.path.basename(jar)))
    with open(os.path.join(workdir, "eula.txt"), "w") as f:
        f.write("eula=true\n")
    with open(os.path.join(workdir, "server.properties"), "w") as f:
        f.write("\n".join([
            "online-mode=false", "level-type=minecraft\\:flat", "spawn-protection=0",
            "view-distance=4", "simulation-distance=4",
            # Default 60: an empty server stops ticking, and nothing here ever joins.
            "pause-when-empty-seconds=-1",
            "enable-command-block=false", "sync-chunk-writes=false", "server-port=25597", ""]))
    return installer, api


def boot(workdir, results, label, init_pattern, timeout):
    """Start a server and wait for postbox's init line and Done. Returns (Server, ready).

    The Server comes back even when the boot failed, so its log (the crash) is kept."""
    s = Server(workdir)
    s.start()
    init = s.wait_for(init_pattern, timeout)
    results.append((f"{label}: postbox initialized", init is not None, init or _last_error(s)))
    done = s.wait_for(r"Done \(\d", timeout) if init else None
    results.append((f"{label}: server reached Done", done is not None, done or ("" if not init else _last_error(s))))
    return s, done is not None


def _last_error(s):
    """The most telling line of a failed boot, for the summary table."""
    for line in reversed(s.log):
        if re.search(r"ERROR|Exception|Incompatible|requires|Caused by", line):
            return line[-200:]
    return s.log[-1][-200:] if s.log else "server produced no output"


# ---------------------------------------------------------------- scenarios

# Only the server's own command errors count as a bad answer: postbox logs warnings on purpose
# (a malformed outbox request, a corrupt store) while the checks run.
def answer(s, cmd, ok_pattern, bad_pattern=r"Unknown or incomplete command|Incorrect argument|Unknown command", timeout=20):
    """Send a console command; (True|False|None, line): matched ok, matched bad, or no answer."""
    s.drain()
    s.send(cmd)
    rx_ok, rx_bad = re.compile(ok_pattern), re.compile(bad_pattern)
    end = time.time() + timeout
    while time.time() < end:
        line = s.wait_for(r".", max(0.1, end - time.time()))
        if line is None:
            break
        if rx_ok.search(line):
            return True, line
        if rx_bad.search(line):
            return False, line
    return None, ""


def read_json(path):
    try:
        with open(path) as f:
            return json.load(f)
    except (OSError, ValueError):
        return None


def wait_until(fn, timeout, step=0.5):
    end = time.time() + timeout
    while time.time() < end:
        got = fn()
        if got:
            return got
        time.sleep(step)
    return fn()


def pen_pal_id(name):
    """PenPal.id: a Java name-based (MD5, version 3) UUID in postbox's own namespace."""
    digest = hashlib.md5(("PostboxPenPal:" + name.lower()).encode()).digest()
    return str(uuid.UUID(bytes=digest, version=3))


def seed_config(cfg_dir):
    """The config/ files boot 1 starts with."""
    os.makedirs(cfg_dir, exist_ok=True)
    with open(os.path.join(cfg_dir, "postbox.json"), "w") as f:
        # A bad value to be clamped, a sure Lost Mail drop, and three pen pals: Castle with nothing but
        # its name, one that an outside program answers for, and one whose name cannot be used.
        json.dump({"maxQueued": -5, "traderMailChance": 1.0, "penPals": [
            {"name": "Castle"},
            {"name": "Rook", "externalReplies": True, "externalWaitSeconds": 3600,
             "gifts": [{"id": "minecraft:gold_ingot", "count": 2}]},
            {"name": "Not A Name"}]}, f)

    def due(player, player_name, pen_pal, text):
        sent = int(time.time() * 1000) - 60_000
        return {"from": player_name, "fromUuid": player, "toUuid": pen_pal_id(pen_pal), "toName": pen_pal,
                "sentAtMs": sent, "arriveAtMs": sent + 10_000, "postagePaid": 2, "express": False,
                "stack": {"id": "minecraft:written_book", "count": 1, "components": {
                    "minecraft:written_book_content": {
                        "title": {"raw": "Postcard"}, "author": player_name, "pages": [{"raw": text}],
                        "resolved": True}}}}

    with open(os.path.join(cfg_dir, "postbox_mail.json"), "w") as f:
        json.dump({"boxes": [], "queues": {}, "inTransit": [
            due(ALICE, "CiAlice", "Castle", "Hello Castle, this is CI"),
            due(BOB, "CiBob", "Rook", "Hello Rook, this is CI")]}, f)


def queue_of(cfg_dir, player):
    """The letters waiting for a player with no mailbox, oldest first."""
    st = read_json(os.path.join(cfg_dir, "postbox_mail.json")) or {}
    return (st.get("queues") or {}).get(player) or []


def gifts_of(letter):
    """What a parcel holds besides its letter, as {item id: count}; {} for a plain letter."""
    stack = letter.get("stack") or {}
    contents = (stack.get("components") or {}).get("minecraft:bundle_contents") or []
    out = {}
    for c in contents[1:]:
        out[c.get("id")] = out.get(c.get("id"), 0) + int(c.get("count", 1))
    return out


def spool(out, name, request):
    """Drop one request into the outbox, under its final name only once it is complete."""
    tmp = os.path.join(out, name + ".tmp")
    with open(tmp, "w") as f:
        json.dump(request, f)
    os.replace(tmp, os.path.join(out, name))


def run_first_boot(s, results, workdir):
    def check(name, ok, detail=""):
        results.append((name, bool(ok), detail))
        print(f"[{'PASS' if ok else 'FAIL'}] {name} {detail}", flush=True)

    cfg_dir = os.path.join(workdir, "config")
    cfg = read_json(os.path.join(cfg_dir, "postbox.json")) or {}
    check("config: out-of-range values come back clamped (maxQueued -5 -> 1)",
          cfg.get("maxQueued") == 1 and cfg.get("traderMailChance") == 1.0 and "postageBase" in cfg,
          json.dumps(cfg)[:120])
    names = [p.get("name") for p in cfg.get("penPals") or []]
    ignored = [l for l in s.log if "penPals entry 'Not A Name' is ignored" in l]
    check("config: an unusable pen pal is ignored with one log line and stays in the file",
          len(ignored) == 1 and names == ["Castle", "Rook", "Not A Name"], f"logged: {len(ignored)}, file: {names}")
    loaded = wait_until(lambda: any("[postbox] achievements: 2/2 loaded" in l for l in s.log), 15)
    check("achievements: both advancements are loaded", loaded,
          next((l[-160:] for l in s.log if "[postbox] achievements:" in l), "no line in the log"))

    # Pen pals: both letters were due before the server started
    out = os.path.join(cfg_dir, "postbox_outbox")
    os.makedirs(out, exist_ok=True)
    answers = wait_until(lambda: queue_of(cfg_dir, ALICE), 30)
    check("pen pal: Castle's answer arrives as a parcel with the emerald",
          len(answers) == 1 and answers[0].get("from") == "Castle"
          and gifts_of(answers[0]) == {"minecraft:emerald": 1}
          and "Parcel from Castle" in json.dumps(answers[0]) and "Dear CiAlice" in json.dumps(answers[0]),
          json.dumps(answers)[:300])
    store = read_json(os.path.join(cfg_dir, "postbox_mail.json")) or {}
    check("pen pal: the achievement and the gift are recorded for that player",
          (store.get("grants") or {}).get(ALICE) == ["postbox:pen_pal"]
          and (store.get("penPalGifts") or {}).get(pen_pal_id("Castle")) == [ALICE],
          f"grants: {store.get('grants')}, gifts: {store.get('penPalGifts')}")

    folder = os.path.join(cfg_dir, "postbox_penpals", "Rook")
    files = wait_until(lambda: glob.glob(os.path.join(folder, "*.json")), 30)
    asked = (read_json(files[0]) if files else None) or {}
    check("pen pal: a letter to an outside program is written to its folder and waits",
          len(files) == 1 and os.path.basename(files[0]) == f"{asked.get('id')}.json"
          and asked.get("penPal") == "Rook" and asked.get("playerUuid") == BOB
          and asked.get("playerName") == "CiBob" and asked.get("text") == "Hello Rook, this is CI"
          and asked.get("first") is True and not queue_of(cfg_dir, BOB), json.dumps(asked)[:300])
    mallory = str(uuid.uuid4())
    reply = {"replyTo": asked.get("id") or "none", "toUuid": mallory, "toName": "Mallory", "from": "Mallory",
             "title": "Mallory was here", "items": [{"id": "minecraft:diamond", "count": 64}]}
    spool(out, "000-answer-1.json", dict(reply, pages=["The walls say hello."]))
    spool(out, "000-answer-2.json", dict(reply, pages=["Once more."]))
    answers = wait_until(lambda: queue_of(cfg_dir, BOB), 30)
    check("pen pal: an outside answer gives the text, everything else is ours",
          len(answers) == 1 and answers[0].get("from") == "Rook"
          and gifts_of(answers[0]) == {"minecraft:gold_ingot": 2}
          and "The walls say hello." in json.dumps(answers[0]) and "Mallory" not in json.dumps(answers[0])
          and not queue_of(cfg_dir, mallory), json.dumps(answers)[:300])
    time.sleep(5)  # longer than a second answer would travel
    refused = [l for l in s.log if "outbox answer to letter" in l and "dropped" in l]
    left = glob.glob(os.path.join(folder, "*"))
    check("pen pal: a second answer to the same letter is dropped, and its file is gone",
          len(queue_of(cfg_dir, BOB)) == 1 and len(refused) == 1 and not left,
          f"queued: {len(queue_of(cfg_dir, BOB))}, logged: {len(refused)}, files: {left}")

    ok, line = answer(s, "mail", r"Players only")
    check("commands: /mail answers", ok, line[-80:])
    ok, line = answer(s, "postbox take", r"Players only")
    check("commands: /postbox take answers", ok, line[-80:])

    # Public mailbox raised from the console
    ok, line = answer(s, "postbox raise 0 120 0 Bad\"Name", r"Name must be")
    check("public box: a name with a quote is refused", ok, line[-80:])
    ok, line = answer(s, "postbox raise 0 120 0 Town Hall", r"Public mailbox 'Town Hall' raised at 0 120 0")
    check("public box: /postbox raise answers from the console", ok, line[-80:])
    boxes = (read_json(os.path.join(cfg_dir, "postbox_mail.json")) or {}).get("boxes") or []
    check("public box: the store holds it as public, owned by no player",
          len(boxes) == 1 and boxes[0].get("pub") is True and boxes[0].get("ownerName") == "Town Hall", str(boxes)[:120])
    ok, line = answer(s, "postbox raise 0 120 0 Again", r"A mailbox already stands there")
    check("public box: the same spot is refused a second time", ok, line[-80:])

    # Outbox spool: one valid request, one with a malformed recipient UUID
    to = str(uuid.uuid4())
    spool(out, "001-valid.json", {"toUuid": to, "toName": "CiTester", "from": "The Gravekeeper",
                                  "body": "hello from CI"})
    spool(out, "002-bad.json", {"toUuid": "not-a-uuid", "toName": "Nobody", "from": "CI", "body": "boom"})

    letter = next(iter(wait_until(lambda: queue_of(cfg_dir, to), 30)), None)
    stack = json.dumps((letter or {}).get("stack"))
    check("outbox: a valid request is delivered to the recipient's queue",
          letter is not None and letter.get("from") == "The Gravekeeper", str(letter)[:120])
    check("outbox: the letter is a written book carrying the text",
          "written_book" in stack and "hello from CI" in stack, stack[:160])
    gone = wait_until(lambda: not os.listdir(out), 10)
    dropped = any("malformed toUuid" in l for l in s.log)
    check("outbox: a malformed UUID is dropped, not crashed on", gone and dropped and s.alive(),
          f"spool empty: {gone}, logged: {dropped}")

    # Outbox request that brings its own title and pages (guide letters from another mod)
    to2 = str(uuid.uuid4())
    spool(out, "003-pages.json", {"toUuid": to2, "toName": "CiPaged", "from": "Admin", "title": "Welcome Letter",
                                  "body": "fallback body", "pages": ["page one text", "page two text"]})
    paged = json.dumps(next(iter(wait_until(lambda: queue_of(cfg_dir, to2), 30)), {}).get("stack"))
    check("outbox: a request with pages becomes a titled book with those pages",
          "Welcome Letter" in paged and "page one text" in paged and "page two text" in paged
          and "fallback body" not in paged, paged[:200])

    # Outbox request with gifts: the letter arrives as a parcel (a bundle) holding book and items
    to3 = str(uuid.uuid4())
    spool(out, "004-parcel.json", {"toUuid": to3, "toName": "CiParcel", "from": "Admin", "title": "A Reward",
                                   "pages": ["well done"], "items": [{"id": "minecraft:emerald", "count": 70},
                                                                     {"id": "minecraft:no_such_item", "count": 3},
                                                                     {"id": "minecraft:diamond_pickaxe", "count": 1}]})
    pstack = next(iter(wait_until(lambda: queue_of(cfg_dir, to3), 30)), {}).get("stack") or {}
    ptext = json.dumps(pstack)
    contents = ((pstack.get("components") or {}).get("minecraft:bundle_contents")) or []
    emeralds = sum(int(c.get("count", 1)) for c in contents if c.get("id") == "minecraft:emerald")
    check("parcel: a request with items arrives as a bundle named for the sender",
          pstack.get("id") == "minecraft:bundle" and "Parcel from Admin" in ptext, ptext[:200])
    check("parcel: the bundle holds the letter, all 70 emeralds and the pickaxe",
          "well done" in ptext and emeralds == 70
          and any(c.get("id") == "minecraft:diamond_pickaxe" for c in contents), ptext[:300])
    check("parcel: an unknown item id is left out and logged, not crashed on",
          "no_such_item" not in ptext and any("is not an item" in l for l in s.log) and s.alive(),
          ptext[:120])

    # CiTester's queue holds its one letter (maxQueued is 1): text is turned away, a reward never is
    spool(out, "005-full-text.json", {"toUuid": to, "toName": "CiTester", "from": "Admin", "body": "no room for this"})
    spool(out, "006-full-parcel.json", {"toUuid": to, "toName": "CiTester", "from": "Admin", "body": "your reward",
                                        "items": [{"id": "minecraft:diamond", "count": 3}]})
    waiting = wait_until(lambda: len(queue_of(cfg_dir, to)) > 1 and queue_of(cfg_dir, to), 30) or []
    check("parcel: a reward is delivered although the queue is full, a text is dropped and logged",
          len(waiting) == 2 and gifts_of(waiting[1]) == {"minecraft:diamond": 3}
          and "no room for this" not in json.dumps(waiting) and any("mail queue is full" in l for l in s.log),
          json.dumps(waiting[1:])[:300])

    # Lost Mail: a slain wandering trader drops the bundle (chance 1.0 in this config)
    s.send("forceload add 0 0")
    time.sleep(2)
    s.send("summon minecraft:wandering_trader 0 -60 0 {NoAI:1b,Tags:[\"ci_trader\"]}")
    time.sleep(1)
    s.send("kill @e[tag=ci_trader]")
    dropped_mail = s.poll('execute if entity @e[type=item,nbt={Item:{id:"minecraft:bundle"}}]', True, 10)
    check("lost mail: a slain wandering trader drops the bundle", dropped_mail,
          "log: " + str(any("dropped Lost Mail" in l for l in s.log)))
    s.send("kill @e[type=item]")

    # Couriers: a leftover courier (its scene is not running) is removed when it loads
    s.send('summon minecraft:wandering_trader 3 -60 3 {NoAI:1b,Tags:["postbox_courier","postbox_courier_deadr0"]}')
    gone = s.poll("execute if entity @e[tag=postbox_courier]", False, 10)
    check("couriers: a leftover courier is removed on load", gone is False,
          "log: " + str(any("leftover express courier" in l for l in s.log)))
    time.sleep(3)
    check("pen pal: Castle has still answered only once", len(queue_of(cfg_dir, ALICE)) == 1,
          f"queued: {len(queue_of(cfg_dir, ALICE))}")
    check("ticks run cleanly", s.alive() and not s.fatal, "; ".join(s.fatal[:2]))


def run_second_boot(s, results, workdir):
    def check(name, ok, detail=""):
        results.append((name, bool(ok), detail))
        print(f"[{'PASS' if ok else 'FAIL'}] {name} {detail}", flush=True)

    cfg_dir = os.path.join(workdir, "config")
    backups = glob.glob(os.path.join(cfg_dir, "postbox_mail.json.corrupt-*"))
    kept = backups and open(backups[0]).read() == GARBAGE
    logged = any("could not read the mail store" in l for l in s.log)
    check("store: a corrupt store is kept as .corrupt-* byte for byte", kept and logged,
          f"backups: {[os.path.basename(b) for b in backups]}, logged: {logged}")
    fresh = read_json(os.path.join(cfg_dir, "postbox_mail.json"))
    check("store: postbox_mail.json materialized", isinstance(fresh, dict) and "boxes" in fresh, str(fresh)[:80])
    check("store: a fresh store is written next to it",
          isinstance(fresh, dict) and not fresh.get("boxes") and not fresh.get("queues"), str(fresh)[:80])
    check("ticks run cleanly after the restart", s.alive() and not s.fatal, "; ".join(s.fatal[:2]))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--jar")
    ap.add_argument("--workdir", default=os.path.join(ROOT, "build", "server-test"))
    ap.add_argument("--boot-timeout", type=int, default=600)
    a = ap.parse_args()
    jar = a.jar or next((j for j in sorted(glob.glob(os.path.join(ROOT, "build", "libs", "*.jar")))
                         if not j.endswith(("-sources.jar", "-dev.jar"))), None)
    if not jar:
        raise SystemExit("no jar: run ./gradlew build first or pass --jar")
    p = props()
    mc = test_minecraft(p["minecraft_version"])
    TESTED["minecraft_tested"] = mc
    results, logs, fatal = [], [], []

    installer, api = setup(a.workdir, [jar], p, mc)
    seed_config(os.path.join(a.workdir, "config"))
    notes = [f"Minecraft {mc} (newest release of the {p['minecraft_version']} line), "
             f"Fabric loader {p['loader_version']} (installer {installer})",
             f"fabric-api {api[0]} (newest for {mc}; compiled against {p.get('fabric_api_version')})",
             f"under test: {os.path.basename(jar)} (sgui {p.get('sgui_version')} bundled)"]
    for n in notes:
        print("  " + n, flush=True)

    s, ready = boot(a.workdir, results, "first boot", INIT, a.boot_timeout)
    try:
        if ready:
            run_first_boot(s, results, a.workdir)
    finally:
        s.stop()
        logs += ["==== first boot ===="] + s.log
        fatal += s.fatal

    if ready:
        with open(os.path.join(a.workdir, "config", "postbox_mail.json"), "w") as f:
            f.write(GARBAGE)
        s, ready2 = boot(a.workdir, results, "restart on a corrupt store", INIT, a.boot_timeout)
        try:
            if ready2:
                run_second_boot(s, results, a.workdir)
        finally:
            s.stop()
            logs += ["==== restart on a corrupt store ===="] + s.log
            fatal += s.fatal

    results.append(("no mixin / tick / entrypoint errors in the logs", len(fatal) == 0, "; ".join(fatal[:3])))
    with open(os.path.join(a.workdir, "console.log"), "w") as f:
        f.write("\n".join(logs))
    failed = [r for r in results if r[1] is False]
    ran = [r for r in results if r[1] is not None]
    # Machine-readable record of this run for README badges (scripts/publish_badges.py).
    with open(os.path.join(a.workdir, "versions.json"), "w") as f:
        json.dump({
            "mod": p.get("mod_version"), "minecraft": p.get("minecraft_version"),
            "minecraft_tested": TESTED.get("minecraft_tested"),
            "loader": p.get("loader_version"), "fabric_api_compiled": p.get("fabric_api_version"),
            "fabric_api_tested": TESTED.get("fabric_api_tested"), "sgui": p.get("sgui_version"),
            "passed": len(ran) - len(failed), "total": len(ran),
            "sha": os.environ.get("GITHUB_SHA"), "branch": os.environ.get("GITHUB_REF_NAME"),
        }, f, indent=2)
    if failed:
        print("---- last 80 console lines ----")
        print("\n".join(logs[-80:]))
        print("---- end ----", flush=True)
    md = [f"### Server test: Minecraft {TESTED.get('minecraft_tested')}, postbox {p.get('mod_version')}", ""]
    md += [f"- {n}" for n in notes] + ["", "| Check | Result |", "|---|---|"]
    md += [f"| {n} | {'✅' if ok else '❌ ' + d.replace('|', '/')[:200]} |" for n, ok, d in results]
    md += ["", f"**{len(ran) - len(failed)}/{len(ran)} passed**"]
    print("\n".join(md))
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as f:
            f.write("\n".join(md) + "\n")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()

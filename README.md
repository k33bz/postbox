# Postbox

An in-game **mail system** for Fabric dedicated servers. Entirely server-side — vanilla
clients connect with no mods, no resource pack. Mail is real: letters are book items,
postage is emeralds, and delivery takes time proportional to distance (unless you bribe
the post office).

**For Minecraft 26.4.1** (branch `main`), **26.3** (branch `26.3`), **26.2** (branch `26.2`) and **26.1.x** (branch `26.1`) · Java 25

| Branch | Minecraft | Status |
|---|---|---|
| `main` | 26.4.1 | [![build main](https://github.com/k33bz/postbox/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/k33bz/postbox/actions/workflows/build.yml?query=branch%3Amain) ![mod main](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2Fmain%2Fmod.json) ![minecraft main](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2Fmain%2Fminecraft.json) ![loader main](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2Fmain%2Floader.json) ![fabric-api main](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2Fmain%2Ffabric-api.json) ![sgui main](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2Fmain%2Fsgui.json) ![server-test main](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2Fmain%2Fserver-test.json) |
| `26.3` | 26.3 | [![build 26.3](https://github.com/k33bz/postbox/actions/workflows/build.yml/badge.svg?branch=26.3)](https://github.com/k33bz/postbox/actions/workflows/build.yml?query=branch%3A26.3) ![mod 26.3](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.3%2Fmod.json) ![minecraft 26.3](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.3%2Fminecraft.json) ![loader 26.3](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.3%2Floader.json) ![fabric-api 26.3](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.3%2Ffabric-api.json) ![sgui 26.3](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.3%2Fsgui.json) ![server-test 26.3](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.3%2Fserver-test.json) |
| `26.2` | 26.2 | [![build 26.2](https://github.com/k33bz/postbox/actions/workflows/build.yml/badge.svg?branch=26.2)](https://github.com/k33bz/postbox/actions/workflows/build.yml?query=branch%3A26.2) ![mod 26.2](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.2%2Fmod.json) ![minecraft 26.2](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.2%2Fminecraft.json) ![loader 26.2](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.2%2Floader.json) ![fabric-api 26.2](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.2%2Ffabric-api.json) ![sgui 26.2](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.2%2Fsgui.json) ![server-test 26.2](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.2%2Fserver-test.json) |
| `26.1` | 26.1.x | [![build 26.1](https://github.com/k33bz/postbox/actions/workflows/build.yml/badge.svg?branch=26.1)](https://github.com/k33bz/postbox/actions/workflows/build.yml?query=branch%3A26.1) ![mod 26.1](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.1%2Fmod.json) ![minecraft 26.1](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.1%2Fminecraft.json) ![loader 26.1](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.1%2Floader.json) ![fabric-api 26.1](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.1%2Ffabric-api.json) ![sgui 26.1](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.1%2Fsgui.json) ![server-test 26.1](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fk33bz%2Fpostbox%2Fbadges%2F26.1%2Fserver-test.json) |

## Raising a mailbox

1. Place an **end rod**.
2. Place the **Rainbow Mailbox** head on top ([minecraft-heads.com head #39194](https://minecraft-heads.com/custom-heads/head/39194-rainbow-mailbox)).

The head snaps into a proper mailbox — stretched to real-mailbox proportions on its post —
with a floating `<Owner>'s Mailbox` label. Default cap: **1 mailbox per player**
(`maxBoxesPerPlayer`). Breaking the end rod dismantles the box: displays vanish, the head
drops back, and any letters still inside slide safely into your queue.

Admins can hand out heads with:

```
/give @p player_head[profile={name:"RainbowMailbox",properties:[{name:"textures",value:"<texture from MailboxHead.java>"}]}]
```

### Public mailboxes

An operator (or the console) can raise a mailbox that belongs to nobody:

```
/postbox raise <x> <y> <z> <name>
```

It places an end rod at that spot and a mailbox labelled `<name> Mailbox` on it (`/postbox raise ... Public` gives `Public Mailbox`). Anyone who
clicks it sees their **own** waiting letters and takes them there, which is how a player with no
mailbox of their own reads mail. Sneak-click opens the send form as usual. A creative-mode
operator removes it by breaking the end rod.

### Mail from other mods, and parcels

Another server-side mod posts mail by dropping a JSON file into `config/postbox_outbox/`:
`toUuid`, `toName`, `from`, `body`, and optionally `title`, `pages` and `items`. With `items`
(a list of `{"id": "minecraft:emerald", "count": 16}`) the letter arrives as a **parcel**: a bundle
named `Parcel from <sender>` holding the book and the items, taken from the mailbox like any
letter. A text-only request is dropped (with a log line) when the recipient's queue is full; one
with items never is, because the mod that sent it has already recorded the reward as paid.

## Using a mailbox

- **Right-click** (owner only): opens the 3×3 **inbox**. Up to 9 letters; taking one
  backfills FIFO from your queue. A **red flag** stands while the inbox is nonempty.
- **Sneak + right-click** (anyone, any box — including your own): opens the **send form**,
  a native dialog with a recipient dropdown (online players first, then [pen pals](#pen-pals),
  then every known offline player), a multiline message field, a *Send* dropdown (*My message*,
  *My message and the item in my main hand*, *The book in my main hand*), and an *extra postage*
  slider.
- **Search note:** dialogs are static forms, so the Search field works via the **Filter**
  button — type a few letters, press Filter, and the form re-opens with the dropdown
  narrowed to matches. An empty search shows everyone again.
- The **message** becomes a signed "Postcard" book, folded into pages that fit. Line breaks and
  quotes arrive as typed.
- `/mail check` shows inbox/queue counts and every letter still in transit with its ETA.
- `/postbox testsend <player> [extra]` and `/postbox take` are the command twins of the send
  form and the inbox (for scripted test clients). Like the form and the inbox, they only work
  while you stand at your own mailbox.

### Mailing an item

Hold it, open the send form and choose *My message and the item in my main hand*. The whole stack
leaves your hand and arrives as a **parcel**: a bundle named `Parcel from <you>` with your message as
a card (`(no message)` if you wrote nothing) and the stack. Several things at once go in a bundle.

Nothing is taken when the parcel is refused: an empty hand, shulker boxes, a bundle with another
filled bundle inside (unpack it first, which also goes for a parcel you received), an item holding
more data than `itemMailMaxChars`, a full queue, or postage you cannot pay. The stack you are mailing
does not count towards the postage, also when it is emeralds.

### The first letter

Every player is mailed **How to Send Mail** once, on join; players who were here before 0.2.0 get it
on their next join. It is a parcel from the Postmaster with a book and quill, the emeralds for a
letter to the first pen pal at the current prices, and pages with this server's prices and travel
times. `tutorialSkipNames` leaves out bots.

## Pen pals

A pen pal is somebody who is not a player and answers letters. There is one by default, **Castle**, to
try the mail out on: write to it, and the answer comes back with an emerald and completes the *Pen Pal*
advancement (`postbox:pen_pal`). Later letters get a shorter answer without a gift.

- The letter costs and travels like one to a mailbox next door: base price plus length, and the minimum
  delivery time. Only letters, no items, and one unanswered letter at a time; a refused one costs nothing.
- A pen pal's name wins over a player's. On an offline-mode server anybody can join as `Castle`, and
  must not get its mail.
- Each entry of `penPals` in the config has a `name` (1 to 16 letters, digits or `_`) and optionally
  `enabled`, `advancement` (blank = none), `gifts` (`[{"id": "minecraft:emerald", "count": 1}]`, with the
  first answer), `replyTitle`, `replyPages` (first answer), `laterPages` (every later one), `externalReplies`
  and `externalWaitSeconds`. `{player}` in a page becomes the player's name. A book page shows about 200
  characters. An empty list means no pen pals.

### Answers from an outside program

With `externalReplies: true` a pen pal's letters are handed to a program of yours. Each one is a file,
`config/postbox_penpals/<Name>/<id>.json`:

```
{ "id": "…", "penPal": "Castle", "playerUuid": "…", "playerName": "Alice",
  "sentAtMs": 1790000000000, "text": "…", "first": true }
```

`text` is the whole letter, without control characters and cut to 2000 characters. It was typed by a
player: treat it as untrusted. `first` says that this player has not been answered before.

Answer by dropping a file into `config/postbox_outbox/` (write it under another name and rename it to
`*.json` when complete):

```
{ "replyTo": "<id>", "pages": ["Dear Alice, …"] }
```

`body` works instead of `pages`. Only the text is used: who gets the answer, from whom, the title, the
gifts and the advancement come from postbox's own records and config. Each letter is answered once.
After `externalWaitSeconds` (default 240, 5 to 3600) postbox sends the answer from the config and deletes
the file; an answer that comes later, or a second one, is dropped with a log line.

## Postage & delivery

Letters are `written_book` / `writable_book` items; anything else travels in a parcel with one.

| situation | cost (emeralds) |
|---|---|
| dropping mail into the **recipient's own** box | **free**, instant (hand delivery) |
| recipient has a mailbox | `1 + ceil(chars/150) + ceil(distance/512)` |
| recipient has **no** mailbox | `1 + ceil(chars/150) + 3` (poste restante, queue-only, slow: 600 s) |
| a pen pal | `1 + ceil(chars/150)` |
| with an item | `+ 1` (not when dropped into the recipient's own box); a book sent this way still pays for its characters |

- Payment comes from your **inventory only**: emeralds, and emerald **blocks** count as 9.
- **No change, no refunds** — every overpaid emerald **halves** the remaining delivery
  time. A block split that overpays counts as express, and the *extra postage* slider is
  deliberate express (at most 64 extra).
- Delivery time: distance × 1 s per 100 blocks (min 10 s). Mail actually travels — the
  chime, flag, and actionbar `You've got mail` (in rainbow colours) land when it arrives, and a login notice
  `You've got mail (N)` greets returning players.
- Queues are per-player FIFO, capped (`maxQueued`, default 100). A send past the cap is
  **rejected up front** — mail is never silently dropped.

## The Express Courier

When a letter with **any** overpaid postage arrives at a mailbox in a loaded chunk, an
invulnerable **Express Courier** (wandering trader, no trades) and 1-2 llamas appear down
the road, walk to your box, pause for the hand-off, and wander off in a puff of smoke.
Pure theater — an unloaded chunk or a blocked path never delays the actual mail.

## Lost Mail

Any slain wandering trader (vanilla spawns included) has a `traderMailChance` (default
0.35) of dropping a **Lost Mail** bundle: 1-3 undelivered letters mixing gibberish
postcards from fictional senders with excerpts from famous real letters (Sullivan Ballou,
Seneca, van Gogh, Beethoven's Immortal Beloved, Abigail Adams, Pliny, Mozart, Dickinson,
Franklin, Keats).

## Config

`config/postbox.json` (gson, file-only for v1): postage knobs, delivery speeds, queue cap,
courier scene toggle, trader loot chance, sweep interval. Values are clamped to sane ranges when
loaded; a file that can't be parsed is left untouched and postbox runs on defaults until it's
fixed and the server restarts. Keys missing from an older file get their default and are added to it.

New in 0.2.0:

| key | default | what it does |
|---|---|---|
| `itemMailEnabled` | `true` | players may mail the stack in their hand |
| `itemMailSurcharge` | `1` | emeralds on top when a letter carries an item (0 to 10000) |
| `itemMailMaxChars` | `32768` | largest item accepted, in characters of its stored JSON (256 to 1000000) |
| `penPals` | Castle | see [Pen pals](#pen-pals); an entry with an unusable or duplicate name is ignored and logged |
| `tutorialEnabled` | `true` | mail every player *How to Send Mail* once |
| `tutorialItems` | 1 book and quill | what comes with it, a list of `{"id", "count"}` |
| `tutorialPostageChars` | `300` | it also holds the postage for a letter of this length to the first pen pal, at most 64 emeralds; 0 = none |
| `tutorialMaxPerHour` | `30` | first letters an hour, all players together; the others get it on a later join. 0 = no limit |
| `tutorialSkipNames` | `[]` | player names that do not get it; a trailing `*` matches a prefix |

`config/postbox_mail.json` is the mail store. It is saved atomically (temp file, then move). If it
ever can't be parsed at boot, postbox copies it to `postbox_mail.json.corrupt-<millis>` before
starting with an empty store, so nothing is lost: repair the copy and put it back with the server
stopped.

## Store schema (for external tools)

```
{
  "boxes":     [ {id, owner, ownerName, dim, x, y, z, inbox:[letter]} ],
  "queues":    { "<uuid>": [letter, ...] },      // FIFO, oldest first
  "inTransit": [ letter, ... ],
  letter = { from, fromUuid, toUuid, toName, sentAtMs, arriveAtMs,
             postagePaid, express, boxId, stack: <ItemStack JSON>,
             nbt?, advancement? },
  "tutorialSent":   [ "<uuid>", ... ],                   // had the first letter
  "penPalGifts":    { "<pen pal id>": ["<uuid>", ...] }, // had the first answer, and its gift
  "penPalPending":  [ {id, penPal, playerUuid, playerName, dueAtMs} ], // waiting for an outside answer
  "grants":         { "<uuid>": ["<advancement id>", ...] } // completed when the player is next online
}
```

`nbt` is the same item as SNBT and only there when JSON cannot hold the item exactly (it has a single
number type, so data another mod keeps on an item would come back retyped); postbox then reads the item
from `nbt`. `advancement` is completed for the recipient when the letter is delivered. A letter to a pen
pal has the pen pal's id as `toUuid`: a name-based UUID of `PostboxPenPal:` + the name in lower case.

## Future (documented, not built)

- **Web inbox** at mc.kast.ro reading `postbox_mail.json` (read-only: boxes + queues per
  authenticated player, rendering `stack` book pages).
- **Discord bridge**: a bot appending letters to `queues{}` authored `Discord/<name>`
  (fromUuid empty, no box) — the in-game side already delivers queue letters on inbox
  open and counts them in `/mail check`.

## Building

```
./gradlew build
```

## Branches, CI and releases

| Branch | Minecraft | Jar |
|---|---|---|
| `main` | 26.4.1 | `postbox-<version>+26.4.1.jar` |
| `26.3` | 26.3 | `postbox-<version>+26.3.jar` |
| `26.2` | 26.2 | `postbox-<version>+26.2.jar` |
| `26.1` | 26.1.2 | `postbox-<version>+26.1.2.jar` |

Identical code on every branch; only `gradle.properties` differs (loader, fabric-api, the bundled
sgui build and the dev run dir, following sanctuary's branch of the same Minecraft version). Each
jar only loads on its own Minecraft line.

Every push and PR builds, runs the unit tests, and boots a real Fabric server twice
(`scripts/server_test.py`): config clamping, the mail store, the advancements, letters to two pen pals
(answered from the config and by an outside program), `/mail`, the outbox spool (a valid request
delivered as a written book, a malformed one dropped, a parcel delivered to a full queue), Lost Mail
from a slain trader, leftover couriers removed, then a restart on a corrupt store that must be backed
up, not wiped. The unit tests include real item stacks (`ItemMailTest`): the game's registries are
loaded without a server, and every item in the game has to come out of a parcel unchanged.
Placing a mailbox and the dialog/inbox need a player, so they stay with the mineflayer harness.

Releases are per line: push a tag `v<mod_version>+<minecraft_version>` (for example
`v0.1.3+26.1.2`) on that line's branch. CI checks the tag against the commit, builds, runs the
server test, and publishes the jar as a [GitHub release](../../releases) with notes from
`CHANGELOG.md`. Only `main` releases are marked latest.

## License

MIT

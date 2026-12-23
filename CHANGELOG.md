# Changelog

## 0.1.7

- **A public mailbox is no longer labelled as somebody's.** A box raised with `/postbox raise <x y z> Public` reads `Public Mailbox`, not `Public's Mailbox`, on its floating label and in the send form. Players' own boxes are unchanged. A public box raised before this keeps its old label until it is broken and raised again.

## 0.1.6

- **Parcels: outbox requests can carry items.** A drop-file in `config/postbox_outbox/` may now have `items`, a list of `{"id": "minecraft:emerald", "count": 16}` lines. With at least one valid line the letter arrives as a bundle named `Parcel from <sender>` holding the book and the items; the recipient takes it from the mailbox like any letter and unpacks it by right-clicking. Counts above a stack are cut into stacks (at most 26 gift stacks per parcel). An unknown item id is left out and logged, and the letter still goes. Requests without `items` behave exactly as before. Player-to-player mail is unchanged: only books.
- Unit tested (`ParcelsTest`); the server test spools a parcel and checks the bundle's contents.

## 0.1.5

- **Public mailboxes.** `/postbox raise <x y z> <name>` (operators and the console) raises a mailbox that no player owns, labelled `<name>'s Mailbox`. It places the end rod itself. Anyone who clicks it sees their own waiting letters and takes them from there, so a player without a mailbox of their own can finally read mail: before this, letters for such a player sat in the queue with no way to collect them. Sneak-click still opens the send form. `/postbox take` works at a public box too and takes from your own waiting letters. Letters are shown straight from the queue and matched by identity when taken, so closing the screen or a queue that changed underneath it cannot lose or swap one.
- A public box is not a person: it is left out of the recipient list, and nothing is delivered into it. Its owner id is a name-based UUID in its own namespace, so it cannot collide with a player's, online or offline. Names are 1 to 24 letters, digits, spaces, `_` or `-`.
- A creative-mode operator removes one by breaking its end rod, as with any mailbox; no head drops, because none was spent raising it.
- Unit tested (`PublicBoxesTest`); the server test raises one from the console and checks the store.

## 0.1.4

- **Rainbow mail notice.** The login notice and the arrival actionbar now read `You've got mail` in bold rainbow colours (one colour per letter, red through violet) instead of gold `You have mail.`; the login notice keeps its count, `You've got mail (N)`. Unit tested (`NoticeTextTest`).
- **Outbox requests can bring their own book.** A drop-file in `config/postbox_outbox/` may now carry `title` and `pages` (a list of strings). When `pages` is present the letter is a book with exactly those pages and that title; otherwise `body` is folded as before. `body` is folded every 640 characters, which is more than a book page displays, so a mod sending a long letter should send `pages`. Titles are capped at 32 characters, pages at 50 of 1024 characters each.

## Unreleased

- **Minecraft 26.4.1.** `main` now targets 26.4.1 (loader 0.20.1, fabric-api 0.170.0+26.4.1, Loom 1.20, Gradle 9.9.4); 26.3 moved to its own `26.3` branch. 26.4 replaced the command API: a raw Brigadier argument type now fails when the command tree is built ("Invalid argument type"), so on this line the commands use Minecraft's wrappers (`StringArgument` and `IntegerArgument`; sgui 2.3.0+26.4). No behaviour change. Server test: 18/18 on 26.4.1.

## 0.1.3

Same release on every line: `main` (26.3), `26.2` and `26.1` (26.1.2).

Security review fixes:
- **The mail store can no longer be wiped (High).** If `config/postbox_mail.json` could not be parsed at boot, postbox started with an empty store and saved it straight over the file, losing every mailbox, queued letter and letter in transit (letters are real player items). Now the damaged file is first copied to `postbox_mail.json.corrupt-<millis>` (and postbox refuses to start if even that copy fails), and every save is atomic (temp file, then move), so a crash mid-save can no longer leave a half-written store in the first place. Stray `null` entries in a hand-edited store are dropped instead of crashing lookups. Unit tested (`MailFilesTest`).
- **`/postbox testsend` and `/postbox take` need you at your mailbox (Medium).** These permission-0 twins of the send form and the inbox (for scripted test clients) worked from anywhere in the world, so anyone could send from, and empty, their mailbox without going there. They now follow the same 8-block rule as the send dialog.
- **A malformed outbox request can't crash the server (Medium).** A spool file whose `toUuid` wasn't a UUID was accepted, then parsed inside the server tick at delivery, which crashed the server, and again on every restart because the letter had been saved. Requests are now validated (and normalized) on ingest, and delivery itself no longer throws on a bad recipient.
- **Config hardening (Low).** A `config/postbox.json` that fails to parse is no longer overwritten with defaults; postbox runs on defaults in memory and leaves the file alone. Every knob is clamped to a sane range on load (`postageCharsPerEmerald: 0` made the length charge free, a negative `maxQueued` rejected all mail, a chance above 1 or NaN broke the math). Unit tested (`PostboxConfigTest`).
- **No more immortal leftover couriers (Low).** Express-courier traders are invulnerable and never despawn; if the server stopped, or their chunk unloaded, mid-delivery they stayed in the world forever. Any courier whose scene is no longer running is now removed when it loads, and run tags carry a per-boot id so an old one can never look live.
- **Mailbox ids can't collide (Low).** Ids were game time + box count, which repeats after a dismantle in the same tick; two boxes sharing an id share display tags. New boxes get a random id (existing ids are kept).

Lines and build:
- **Minecraft 26.3.** `main` now targets 26.3; 26.2 moved to its own `26.2` branch; `26.1` stays. Pins follow sanctuary's branch of the same Minecraft version (26.3: loader 0.19.5, fabric-api 0.161.0+26.3, sgui 2.2.1+26.3; 26.2: loader 0.19.5, fabric-api 0.161.0+26.2, sgui 2.1.0+26.2; 26.1.2: loader 0.19.5, the loader gmc101 runs, fabric-api 0.155.3+26.1.2, sgui 2.0.0+26.1).
- **The 26.1 jar no longer bundles the 26.2 sgui.** sgui and the dev run dir were hard-coded in `build.gradle` (`sgui 2.1.0+26.2`, `run262`) and shared by every branch, so the 26.1 jar shipped a 26.2 sgui build. Fabric keeps only the newest bundled copy server-wide, so on a 26.1.2 server it also replaced sanctuary's sgui. Both are now per-line `gradle.properties` values.
- **Each jar only loads on its own Minecraft line.** `fabric.mod.json` takes its `minecraft` range from `minecraft_version`.
- **CI** (`.github/workflows/build.yml`): build, unit tests, and a real-server test (`scripts/server_test.py`, two boots, see the README), plus per-line README badges from the orphan `badges` branch.
- **Releases** (`.github/workflows/release.yml`): pushing `v<mod_version>+<minecraft_version>` on a line's branch checks the tag, builds, runs the server test and publishes the jar (with a `.sha256`) as a GitHub release, with notes from this changelog.

## 0.1.2

- Outbox: claim a request by deleting it first, so a request file that can't be deleted is skipped instead of mailing its recipient on every sweep.

## 0.1.1

- Outbox spool: other server-side mods can post system mail by dropping one JSON file per letter into `config/postbox_outbox/`.

## 0.1.0 and the deep review

- Postbox: Rainbow Mailboxes on end rods, book letters, emerald postage, distance-timed delivery, express wandering-trader couriers, Lost Mail.
- Deep-review fixes: the SNBT label injection (the player name in the mailbox `text_display` summon is escaped; exploitable on offline-mode servers), a bounded hand-delivery flood, owner-only dismantling, and a book duplication.

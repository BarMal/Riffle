# Summon

> **Status (2026-12-17).** This is the target for Summon on a conventional slab phone, and the honest state of the code
> today. Where the two differ, the target wins. Summon stays behind `FeatureSettings.summon`. It is a View of **Home**
> ([ADR 0003](../architecture/adr/0003-places-and-views.md)): it adds no Place and no layer, and what it shows are
> references to things that already have a home (apps, the Dock's favourites, glances, Summon's own collections).
> The interactive prototype this document was written from is linked in the tracking issue.

Summon is a way to use Home with one thumb: **hold anywhere, a ring opens under the thumb, slide to aim, let go to act**.
It is usable today but hard to set up and slow to learn, because positions move when the ring is edited, going deeper
depends on waiting, and only what the user placed by hand can be reached.

## The rules

1. **Hold is "let me think". Release is "cancel, effect or action".** Nothing happens because time passed with the
   thumb down. The only timer is the short hold that opens the ring.
2. **Eight fixed directions.** The ring always has eight positions, clockwise from the top. An empty position stays
   empty; editing one position never moves another. What the thumb learns stays true.
3. **Reach through to go deeper.** Pushing through an item that holds more opens its level. Every level opens around
   the same centre, where the ring first opened, so each item has one place on the screen and the thumb stays home.
4. **Back is the middle.** In any level below the top, resting the thumb in the centre goes back up one level. Back
   takes no position on the ring.
5. **Every app in five moves.** One position, *All apps*, reaches every installed app.
6. **Branches and leaves.** An app and a category are both branches: pushing through opens what is inside. An app's
   first item is **Open**, followed by its quick actions. The way in and Edit sit on an outer ring beyond each item.

A *move* is one aim: a slide to a position, ended by a push through or by letting go.

## The gesture

| The thumb | What happens |
|---|---|
| Presses and holds (the arm time, 200 ms by default) | The ring opens, centred on the thumb where the screen allows. |
| Moves before the ring opens | Not Summon: the swipe goes to Home's own gestures. |
| Slides towards a position | That position is aimed and its card shows at once. No dwell. |
| Lets go on an app, a shortcut or an action | It runs. |
| Lets go on a category, or in the centre | The ring closes. Nothing else happens. |
| Lets go without ever having left the centre, at the top level | The Summon menu, in three parts: what is on the ring (icons), where to go (Search, Library, Stream, less what the ring already holds) and what to set up (edit the ring, ring settings, Settings, turn off Summon). |
| Pushes through an item that holds more | Its level opens around the same centre. |
| Rests in the centre of a level (450 ms by default, in Feel > Advanced) | The level above opens around the same centre. The hub is a back arrow. The count starts once the thumb has stayed in the centre for a moment (200 ms), so crossing it on the way elsewhere starts nothing; then the hub's ring fills and the items go out one by one. One rest goes up one level: going up again takes leaving the centre and resting there again. |

The ring opens under the thumb and does not move for the rest of the gesture: every level is drawn around that
centre, whole, its eight positions where they always are, and aim is always measured from it. A path is therefore a
sequence of directions from one point. Near a screen edge the ring cannot sit under the thumb, so it opens just inside
the edge.

After going in the thumb is still out where it pushed, and nothing is pushed through until it has come back in towards
the centre; sweeping round to another item and letting go needs no return. In an app's level Open sits right where the
thumb came in, already aimed, so pushing through an app and letting go opens it. In any other level the position under
the thumb is not aimed at until the thumb has left it.

Passing through the centre does nothing; only resting there goes back. Letting go on an app without pushing through
still opens it.

### Levels

- A level shows at most seven items. The eighth and later items sit behind a **More** item in the last place. The
  position opposite the one you came in by stays empty.
- An app's own level fans out from the direction you came in: **Open** straight on, then its quick actions
  (conversations, places) alternately to each side.
- An ordered level (letters, categories, apps in a category) runs clockwise from just past the empty position, so its
  order reads round the ring.

### The outer ring

Aiming at an item shows a small outer ring beyond it, dimmed until the thumb slides out to it.

- **Straight on, and anywhere clockwise of it, is the way in** for anything that holds more: an app, a category, More,
  an action with steps of its own.
- **Edit is one step anticlockwise of straight on**, in the same place for every app and category. It opens the ring
  editor at that position (or the category editor for a category inside *All apps*).
- **Out on the outer ring the item stays chosen**: sweeping sideways picks among its chips, not the neighbouring item.
  Sliding back in frees the aim.

Quick actions belong to the app, so they follow it wherever it sits, including inside *All apps*.

With Categories chosen and no categories made yet, *All apps* shows the suggested categories (nothing is stored until
they are edited), so the choice shows on the ring at once.


## All apps

One position on the ring is *All apps*. It has two layouts, chosen in Summon's settings.

**Alphabet** (the default; it needs no set-up). Seven letter groups (ABC, DEF, GHI, JKL, MNO, PQRS, T–Z), then the
letters in the group, then the apps under the letter. A letter with one app opens straight to it. Every app is four
moves away, or five when a letter holds more than seven apps.

**Collections** (called categories in the rest of this section, and in the code, where they show under *All apps*). A
collection is one thing: a name, an icon and what it holds. It can sit on the ring, show under *All apps* ("Show in All
apps" in its editor), or both; Settings has one list of them and one editor. An app has one place under *All apps*:
showing a collection there takes its apps out of the collections already there, and it may still repeat in collections
that are not shown there.

Seven categories a level. A category holds apps and other categories, so a crowded category is fixed by
putting a category inside it, not by adding an eighth. Categories are Summon's existing collections
(`SummonCollection`, which already nest); an app in no category sits in *Other*.

Within a category the user chooses the order:

- **Title**: alphabetical. Positions only change when apps are installed or removed.
- **Most used**: by launches. Positions are re-ranked at most once a week, never while the ring is open, so they stay
  learnable. Without usage access this falls back to Title and says so in settings.

With the prototype's 53 sample apps, Categories puts about 37 apps at three moves and the rest at four or five.

## The card

The card names what letting go will do. It sits just above the ring, where the eye already is, clear of the outer
ring; below the ring only when the ring is held too high to leave room above. Split side by side, it keeps the half
the ring is not in.

- **Ring open at the top level, nothing aimed:** nothing changes. Home's header (clock, glance) stays, moved clear of
  the ring, and no card shows.
- **Something aimed:** its card shows at once, with the line that says what letting go does.
- **Inside a level, nothing aimed:** the card names the level you are in.

Kept cards (push through and let go to keep a card open) and rest-to-lock are retired with the dwell timers. What is
live (now playing, a running timer, navigation) shows on Home's own header and in the Stream, which already own it.

Every item on the ring is the same size, the icon size chosen in Settings. Anything that is one app's icon (an app, an
app's shortcut) is drawn bare; anything else (a folder, All apps, More, a glance) is a glyph on a glass disc of
that size, and of the icon shape chosen in Settings > Appearance > Icons (round with the system default). A shortcut's
own icon is cut to that shape too, on a plate when it came already drawn to a shape of its own. A shortcut wears its own icon (the one its app published for it), falling back to the app's icon when it
has none; Open wears the app's icon.

A category and a collection are the same thing to the ring. One made from a store category (Game, Social,
Productivity, Audio, Video, Image, News, Maps, and the rest), or whose name says it is about one ("Games", "My
music"), wears that category's symbol, a controller for Game and so on, in place of its first apps. An icon chosen for it from
an icon pack wins, and "Collection symbols" in the Collections settings turns the symbols off.

A level's items pop in one after another clockwise round the ring, starting where the thumb came in. While the thumb
rests in the hub they go out one after another anticlockwise, starting where the thumb came from, as the countdown to
going back. "Reverse the ring's animation" in Summon's settings swaps the two directions. With reduced motion only
the hub's fill shows.

After going into a level, a push out counts again as soon as the thumb has come back inside the ring of items; it
does not have to return to the centre.

## Editing

- **On the ring.** One editor, drawn as the ring itself: drag an item onto another position and the two swap; drag from
  the shelf onto an empty position to add; drag off the ring to put an item back on the shelf. Every step has Undo.
  The shelf is what the stored ring holds beyond the eight positions.
- **Reached from the ring** by an item's Edit chip, and from Settings (the non-gesture route). Every drag has a tap
  equivalent: tap an item, then tap where it goes.
- **Adding** uses one picker with icons and search, in place of today's text list.
- **Categories** are edited in one list: tap a category to open it, tap an app, then pick where it goes on the same
  ring of seven you launch from; a category with categories inside asks which with one more tap. "+ Category" makes
  one inside the open category.
- **First run.** The ring is filled from the apps used most (or the Dock's favourites without usage access), with
  *All apps* at the lower left, and a short coach shows the three motions: aim, reach through, let go.

## Feel

Settings offers three presets in place of four raw sliders: **Quick**, **Standard** and **Careful**. Each sets the arm
time and the push-through distance. A practice ring in settings lets the user try a preset before leaving the page.
Advanced keeps the two values as sliders.

## Accessibility

- Every gesture has a non-gesture equivalent: the ring's items are also offered as a list by the Summon menu, and both
  editors work by taps alone.
- Positions have spoken labels that name the item and its direction ("Maps, right").
- Touch targets are at least 48 dp. The outer ring's chips are 48 dp targets even where they draw smaller.
- Reduced motion: the ring appears without sliding. Reduced transparency: the glass surfaces fall back
  as everywhere else. The ring, cards and editors are drawn by `GlassSurface` at a weight.

## What is retired

| Retired | Why | Stored data |
|---|---|---|
| Half-folded (tabletop) handling: the fold edge, the press shift | The owner's device is a slab | None stored |
| Slot count 3 to 8 | The ring is always eight | `slotCount` still decodes; slots past eight become the shelf |
| Preview and accept dwell times | Hold is thinking, not a command | `previewMillis`, `acceptMillis` still decode and are ignored |
| Rest to lock, kept cards | Depended on dwell; superseded by reach through | `keepGesture` still decodes and is ignored |

The side-by-side split stays: it serves a slab in landscape, with the ring on the thumb's side and the card on the other.

Stored rings keep decoding. Each change above needs a codec test with data written by the previous version.

## Today, in the code

- `SummonSettings` holds `slotCount` (3 to 8) and `slots` in the user's order; editing shifts positions.
- `SummonGesture` is a pure reducer with three dwell timers (`previewMillis`, `acceptMillis`, and the lock's).
  Folders open by resting on them, and going back is resting in the centre.
- A folder level keeps its origin and leaves the entry direction empty; the ring does not re-centre.
- App quick actions exist as a ring level (#1521).
- `SummonRingEditor` adds and removes only; reordering is by up and down buttons in `SettingsSummonPage`, whose add
  dialog is a text list and whose feel settings are four millisecond sliders.
- There is no way to reach an app that was not placed on the ring or in a collection.

## Slices

Each slice is one issue. The order matters only where stated.

1. **Retire half-folded handling**, keep the side-by-side split.
2. **Eight fixed positions**: the stored ring becomes eight positions that may be empty, plus a shelf; old rings migrate.
3. **Reach through**: the reducer without dwell timers; push through to enter, Back behind you, release rules.
   Needs 2.
4. **The outer ring**: quick actions and Edit. Needs 3.
5. **All apps**: the position, the alphabet layout, More. Needs 3.
6. **Categories**: the categories layout from collections, nesting, ordering by title or most used. Needs 5.
7. **The ring editor**: drag to swap, the shelf, Undo, tap equivalents; opened by Edit. Needs 2 (and 4 for the entry).
8. **The category editor**. Needs 6.
9. **The add picker** with icons and search.
10. **Feel presets and the practice ring**. Needs 3.
11. **First run**: fill from most used, the coach.

## Open questions

- Whether Alphabet should stay the default once categories can be suggested from the Library's own grouping.
- Whether the outer ring is comfortable under a real thumb near the screen's edges, and whether Edit's position is.
  Both need the owner's phone; the prototype was only exercised in a desktop browser engine.
- Whether "Most used" should re-rank weekly or only when asked.

## What this draws on

Marking menus (Kurtenbach and Buxton): eight directions are reliable for about two levels in one stroke. Multi-stroke
marking menus (Zhao and Balakrishnan): re-centring between levels keeps eight directions accurate at three levels and
uses less space, which is why each level is its own stroke from the same centre. Pie menus (Hopkins): fixed positions are what make a radial menu
learnable. Pie Launcher and Niagara: a few favourites by position, everything else by the alphabet.

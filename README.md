# Boss Trip Tracker

See what every boss trip really earned: net profit after every supply, charge and death, and how
lucky you are against the real drop rates, with share cards ready for Discord.

RuneLite's Loot Tracker counts what you got. This plugin also takes off what each trip cost and
measures your uniques against the drop rates, trip by trip and all-time.

No combat or mechanic help of any kind: it only tracks loot, supplies, costs, time and luck.

<p>
  <img src="docs/panel-trip.png" alt="The Trip tab during a Fortis Colosseum run" width="240">
  <img src="docs/panel-history.png" alt="The History tab: waves by week, profit per trip and recent trips" width="240">
  <img src="docs/panel-lifetime.png" alt="The Lifetime tab: totals, drop chances and all-time loot" width="240">
</p>

The one thing it can draw on the game screen is an optional box with your own trip numbers, off by
default:

<p>
  <img src="docs/overlay.png" alt="The overlay box: trip time, wave time and waves" width="258">
  <img src="docs/overlay-goal.png" alt="The overlay box with a kill goal bar" width="258">
</p>

Share cards copy to the clipboard for Discord and save to RuneLite's screenshots folder:

<img src="docs/share-card.png" alt="A share card for the Maggot King" width="380">

## Features

- **Net profit per trip:** loot minus potions, food, runes, ammo, charges (scythe, blowpipe,
  blood fury and more), dropped items and death costs, with net GP/hr.
- **Your prices:** value everything at the GE price when it dropped, at today's GE prices, or
  loot at high alchemy value, which ironman accounts get by default.
- **Luck against the real drop rates:** uniques received vs expected with an exact luck tier,
  your dry streak and worst dry streak by your all-time kill count, and drop chances for each
  unique and the pet.
- **Home:** your account across every boss on one page, first in the dropdown: the share
  card buttons, time, trips, net profit and deaths from tracked trips, every boss kill and all
  the loot RuneLite has saved, your combat tasks and Collection Log slots, your profit goal,
  this year, week and month, your all-time bosses by loot and by kills, most valuable drops,
  pets, luckiest and driest boss and recent trips, each with its icon. Fold away any section
  you don't want.
- **History:** kills per day, week, month and year, a yearly heatmap, your best day per
  period, a profit chart and a card for every trip.
- **Lifetime:** totals, all-time loot from RuneLite's Loot Tracker, supplies by category. Open the
  Collection Log at a boss and the plugin reads that page too: RuneLite's Loot Tracker forgets a
  boss a year after its last drop, and the log keeps every unique, pet and kill count. The
  larger of the two counts is shown, and the Luck card says when the page was last read. (The
  Virtus pieces and Chromium ingot are on all four Forgotten Four pages with one shared count,
  so for those each boss keeps the Loot Tracker's own count. When the log holds more of one
  than the four Loot Tracker records together, the rest dropped on kills the Loot Tracker no
  longer has; where can't be known, so it is put down to the boss it most likely came from:
  the one with the most kills missing from its record, weighed by its drop rate. A slot the
  log has filled still counts as had on the **Cost of the log** card and its forecast.)
- **Records and costs:** each boss's record trips, what dying has cost, what the log has cost so
  far, and supply cost and profit per kill by month.
- **Net GP/hr on rate:** what a boss pays you per hour with average luck (your own common loot,
  kill speed and supply use, with the uniques at their drop rates), beside what you actually
  made, so you can tell a good money maker from a lucky streak.
- **Log forecast:** how many more kills, hours and supplies finishing the boss's log is likely
  to take: the point half of players would be done by, and the point nine in ten would.
- **Setups compared:** the plugin notes which weapons your hits land with, and shows each
  setup's net GP/hr, kills per hour and cost per kill side by side.
- **Splits:** mark a team trip as a split and your uniques, and your teammates', count for
  your share of their value.
- **Trip tags and a profit goal:** tag trips (a setup, a team, a task) and filter History by
  one; set a GP target or an item to save for and watch it fill across every boss, on Home or
  as a row of the overlay.
- **Share cards** for Discord, a **PvM Wrapped** card of your year or month across every boss,
  and optional automatic screenshots after a unique or pet.
- **All-time PvM Wrapped, from day one:** every boss RuneLite already has a kill count or loot
  for, on one card, before you've tracked a single trip: total kills, loot, your top bosses,
  most valuable drops, best times, luckiest and driest boss, and pets.
- **Customize with a live preview:** pick the cards' shape and what goes on them, and see the
  year's, the month's and the all-time card drawn as you tick.
- **Kill goals** with kills per hour and time to goal, and an optional overlay box.

**Supported bosses:** the Maggot King in Vampyrium, Phosani's Nightmare, the Forgotten Four of
Desert Treasure II (Vardorvis, Duke Sucellus, the Whisperer and the Leviathan), Vorkath, the
Phantom Muspah, the Doom of Mokhaiotl, Nex, the Fortis Colosseum and Yama; and the raids: the Theatre
of Blood (Entry, Normal and Hard Mode) and the Fractured Archive (trips, deaths, wipe fees and
supplies; luck once Jagex publishes its drop rates). The dropdown lists bosses alphabetically, with raids under their own
heading. The regular Nightmare's kills aren't tracked yet. Formerly **Maggot King Trip Tracker**.

**Beta:** the raids (the Theatre of Blood and the Fractured Archive) are marked **beta** in the
dropdown. They were built from game logs and the OSRS Wiki and haven't been checked through a
whole completed raid in game yet, so their tracking and numbers may be off.
If something looks wrong at any boss, please open an issue.

## Requirements

- The core RuneLite **Loot Tracker** plugin must be enabled. This plugin reads loot from the
  Loot Tracker's loot events (for the Maggot King, if no loot event arrives, it falls back to
  inventory changes after you open the corpse).

## Details

### Side panel

- **Share card** (camera button next to the boss dropdown): makes an image of the shown
  boss's stats: KC and all loot, your luck tier with uniques received vs expected,
  dry streak, worst dry streak and a count of each unique and the pet, and the loot, costs, net
  profit and net GP/hr of the trips tracked. **Detailed share card** (Configuration → Display) adds
  the drop chances and your recent trips. It's copied to the clipboard, ready to paste into
  Discord, and saved to your RuneLite screenshots folder in a folder of the boss's own
  ("Boss Trip Tracker/Maggot King"); the panel and a chat message say where. Nothing is
  uploaded. Your name is on the card unless you turn off **Show my name on share cards**.
- **Overlay** (off by default): a small box on the game screen built like RuneLite's XP
  tracker box, with the boss icon and up to three rows, each picked from one list: kill goal
  stats (KPH, TTG, kills done or left), trip stats (current kill, trip time, kills, avg kill,
  trip best: this trip's fastest kill), the trip's net profit or net GP/hr, your profit goal
  ("412M / 1B · 41.2%", whatever the boss; hidden while no goal is set), your kills today, this
  week or this month (tracked kills, weeks from Monday), and your luck (the Luck card's tier); rows 2 and 3 can also show nothing. With a goal set there is an optional progress bar.
  At the Fortis Colosseum and the Doom of Mokhaiotl the rows name waves instead of kills ("Wave
  time", "Avg wave", "Waves"), and at raids, raids.
  Turn it on with **Show overlay** in Configuration → Overlay and pick its rows there. Hold
  Alt and drag the box to move it. By default it only shows during a trip.
- **Dropdown** (top of the panel): **Home** first, then every boss. Home is your account
  across every boss, on one page; a boss shows its own Trip, History and Lifetime tabs.
  Entering a tracked boss's area selects it (see **Opens on entry** under Home); otherwise your
  last choice is kept, so you can browse any boss's trips while a trip keeps tracking in the
  background. A green dot marks the boss with a trip in progress. Bosses with modes get a row of chips under the dropdown. A boss that
  hasn't been confirmed in game yet has a "beta" tag in the list and a note under the dropdown
  while it's shown.
- **Home** (the dropdown's first entry, and what the panel shows when you open it from the
  sidebar, unless a trip is in progress: then that boss's Trip tab): your account across every
  boss. At the top:
  - **Share PvM Wrapped cards:** the **2026**, month, **All-time** and **Customize** buttons
    (described below).
  - **Folding:** every section has an eye at the right of its heading that folds it down to the
    heading; the plugin remembers which you folded.
  - **Totals,** under your character's name: **PvM time\***, **Trips\***, **Deaths\*** and
    **Net profit\*** over every finished trip this plugin tracked, then **Boss kills** and
    **All loot** from RuneLite's own records (Chat Commands' kill counts and the Loot
    Tracker's loot, at today's prices). Those two count every kill on the account, on any
    client and from before the plugin was installed, for bosses tracked here or not, so they
    are far larger than the tracked figures; they show "-" until you're logged in and
    RuneLite's prices have loaded. Under them, **Combat tasks** (every tier together) and
    **Log slots** (filled of all there are), as the game counts them; they show "-" until the
    game has sent them (if they stay that way, open the Combat Achievements interface or the
    Collection Log once). Hover a label for what it counts.
  - **The asterisk:** on Home, a figure marked \* covers tracked trips only, that is, the time
    this plugin has been installed and running while you bossed (the line under the page says
    since when). Everything unmarked is all-time, from RuneLite's records. The share cards
    have no asterisks: they say "All kills" and "All loot" where RuneLite's records are added.
  - **Two tabs** under the totals: **All-time** (shown first) is RuneLite's own records for every
    boss on the account; **Recent** is your tracked trips lately. The tab you pick stays chosen
    until the client restarts.
  - **All-time tab:**
    - **Top bosses by loot, Most killed, Most valuable drops, Highlights** and **Pets:** the
      all-time card's own lists, from RuneLite's records, for every boss on the account: the
      five bosses with most loot (kills and loot per kill, with a bar against the first), the five
      killed most with your best time, the six drops that came to most (how many, the price
      each and the boss), the boss with most loot per kill and the drop you've had most of, and
      your pets. The drops show as tiles to start with (the icon with how many on its corner,
      what they came to, the name and the boss), two to a row; **View as list** under them shows
      a list instead and **View as tiles** brings the tiles back. That choice is Home's own: the
      cards have theirs under **Customize**. Hover a line for the detail, including what the plugin itself tracked at that
      boss; click a boss this plugin tracks to show it on the Lifetime tab.
      Highlights opens with the **Drop of all-time** (the item worth most apiece today, as the
      all-time card closes with it), then your luckiest and driest boss among those tracked
      here, all-time, by the share of players with the same kills who are as lucky or as dry
      (each left out while no boss stands out that way).
    - **Bosses:** every boss's icon; hover one for its name. A green tick on an icon means the
      boss opens the panel on its Trip tab when you walk into its area (a green dot: a trip is
      in progress). Click an icon to tick or untick it. A boss without the tick is still tracked:
      the panel is just left as it was (closed, or on whatever you had open), which suits a raid
      where you'd rather keep another plugin's panel up.
  - **Recent tab,** from now outward:
    - **Profit goal:** **Set a goal** takes an amount ("250m", "1.5b") or an item's name,
      which sets the goal at that item's price now. It counts the net profit of every boss's
      trips from the moment you set it, the trip in progress included. The bar says how far
      along you are; the line under it what is left and about how many trips and hours that is
      at the net profit per trip and per hour of the boss you last had shown. It is drawn with a
      pile of coins, or with the item you're saving for. **Change** sets a new one or clears it.
      It can also be a row of the overlay.
    - **This week and month:** since Monday and this month: kills (raids and waves counted in), net
      profit and net GP/hr of the trips tracked in them.
    - **Recent trips:** your last five finished trips at any boss, each with the boss's icon,
      the day, its kills, how long it took and its net profit. Click one to open it in History
      (its boss is selected for you).
    - **This year:** net profit, PvM time, trips and deaths of the trips tracked this calendar
      year, with **Kills** and **All loot** for the year. Once the year has ten tracked trips
      and you're logged in, those two also take in RuneLite's Loot Tracker records that began
      and ended inside the year, as the year's Wrapped card counts them; until then they are the
      tracked trips' kills (marked \*) and net GP/hr.
    - **Best drops:** the **Drop of the month** and the **Drop of the year**, as their cards close
      with them (below). Each shows once its card can be made (3 finished trips this month, 10
      this year).
  - **Wrapped** (the year and month buttons under **Share PvM Wrapped cards**): one image of every boss's tracked
    trips this year (in January, last year) or this month. Right-click the month button to
    pick another month with 3 or more finished trips; the button then names that month until
    you pick again or restart the client. The top block has the icon of the
    boss you fought longest, the card's name ("OSRS: 2026 Wrapped") and yours, and beside them the totals, each a
    small label over its figure, the same eight on a year's card and a month's: PvM time, all
    kills (raids and waves counted in), trips and all loot, then tracked loot, costs, deaths
    and net profit. Under it: one list of your bosses by loot (the top six), each with
    its kills and, for tracked trips, the time fighting and net GP/hr (from an hour of
    fighting); up to eight highlights; your six **Most valuable drops** (every one of an item
    together, how many and what they came to, for items worth 1M or more each: the all-time
    card's list for the period, as a list or as small tiles with the boss under each) and your pets; and across the bottom
    the **Drop of the year** or **Drop of the month**: your most valuable single drop, with
    its boss and, when it dropped on a tracked trip, the kill count and the day. The highlights on to start
    with are the most profitable boss per hour (an hour or more of fighting), the most
    profitable trip, the most profitable month (on a month card,
    the month's most profitable day), the most used food or potion, the most spent on one
    supply, the most charges used, your luck on uniques (with where that puts you: "top
    5%" or "driest 12%" of players with the same kills) and the boss you died at most. Three
    more are on and wait in line, taking a place when one of the first eight has nothing to say
    or would repeat another, in the same order on a year's card and a month's: new Collection Log slots (uniques and pets you had
    never had before), the loot for every GP spent, and the highest round kill count you
    passed (1,000 at the Maggot King). More can be ticked under **Customize**: the unique you
    received most often, potions drunk, the most profitable weekday, your most
    used weapon (trips tracked since version 1.2), the driest streak (the least likely run of
    kills without a unique; only when fewer than one player in three goes that long), the
    longest run of kills without dying, the most profitable day, the
    bosses first killed in the period, the highest net GP/hr on a trip and the most kills in one
    trip. Two highlights never tell the same story: when the most was spent on the item the
    most charges were used of, or the best day is the best trip's day, the later one gives its
    place to the next in line. A year needs 10 finished trips
    and a month 3; with fewer, the year or month before is used. It is copied to the clipboard
    and saved in "Boss Trip Tracker/Wrapped" in your screenshots folder (the all-time card
    too), with your name per **Show my name on share cards**. Time,
    costs, deaths and net profit are only what this plugin tracked. Loot, kills and unique
    counts also take in RuneLite's Loot Tracker: when its record of a boss began and last
    changed inside the year or month, everything in it was earned then, so the card adds what
    that record has beyond your tracked trips (a boss that came out this year, or one you first
    killed this year), for bosses tracked here or not. **All kills** and **All loot** in the top
    block are those larger figures, and **Loot by boss**, **Most valuable drops** and the drop
    of the year or month take the records in too, on every card whether or not a record added
    anything (on a month's it usually didn't: **All loot** then equals **Tracked loot**), so a
    year's card and a month's read the same; the footnote says so, and that everything else
    covers tracked trips only. Under it the card says when tracking began, if that was inside the period, and
    what your tracked loot is valued at: the GE price when it dropped unless **Value items
    at** is set otherwise. That is why a boss's loot here can differ from the all-time card,
    which is all at today's prices. A record that began
    before the period is left out, because it keeps no dates for single kills. A new
    Collection Log slot is only claimed when RuneLite's records and the boss's Collection Log
    page hold no more of the item than your tracked trips do.
  - **All-time PvM Wrapped** (the **All-time PvM** button under those; titled "OSRS: All-time PvM
    Wrapped"): a card that needs nothing this plugin tracked, so
    it works on the day you install it. It is made from what RuneLite's own plugins have saved
    for the account: the kill counts, best times and pet list from Chat Commands, and the loot
    from the Loot Tracker, for every boss and raid and not only the ones tracked here. It shows
    your total boss kills and bosses, the loot RuneLite has at today's prices (the footnote says
    since when), your top five
    bosses by loot (with loot per kill), the five you've killed most with your best time, the
    six drops that came to the most (how many you've had and their total, for drops worth 1M
    or more each; as a list or as tiles), up to five highlights, your pets, and across the
    bottom the **Drop of all-time**: the single item worth most at today's prices (RuneLite
    keeps no date or kill count for it). The highlights: your luckiest and
    driest boss among those tracked here (uniques received against expected, and the share of
    players with the same kills who are as lucky or as dry), the boss with the most loot per
    kill (20 kills with loot or more), and the valuable drop you've had most often. What it can't show, because RuneLite keeps none of
    it: supplies, profit, time and deaths, and anything by year (the records are running totals
    with no dates). The Loot Tracker also forgets a boss a year after its last drop and only has
    kills made with it switched on, so a boss's loot can be from far fewer kills than its kill
    count: how many kills had loot is then in brackets after its kills, and a footnote says so. A boss counts when
    it has a kill count and is on the hiscores or has an NPC or event loot record; skilling
    bosses (Wintertodt, Tempoross, Zalcano) are left out, and records of players or
    pickpocketing are never read. Pets appear once you've opened the Collection Log's pets page
    with Chat Commands on. Your **Combat tasks** and **Log slots** are in its top block too,
    once the game has sent them.
  - **Boss icons on those cards:** a boss tracked here has this plugin's icon; any other boss
    has its icon from the game's hiscores, or its most valuable drop if it isn't on them. If an
    icon hasn't loaded when a card is made, the panel says so and the card can be made again.
  - **Customize** (next to it): a window with the choices on the left and the cards on the
    right, drawn as they would be saved: tabs for the year's, the month's and the all-time card,
    drawn again a moment after each change (the tab follows what you changed). **Exported size**
    shows a card at the size it is saved and pasted. **Wide** (the default) is always two
    columns, 1,184 pixels wide, close to the shape a chat app such as Discord shows a picture
    in before it is clicked, so every card is the same width and only its length changes;
    **Tall** is one long column, as a phone shows a picture. **Most valuable drops as tiles**
    draws the drops as small tiles with each drop's boss under it. A year or month card lists
    the first eight ticked highlights that have something new to show, in the order of the
    list, so untick one to let the next through; the highlights ticked but not on the card
    shown are greyed (hover one for why). Nothing is saved until **Save**; **Defaults** ticks
    what a card starts with.
- **Kill goal** (Trip tab, under the status line): **Set kill goal** to set a kill target and
  see kills per hour, kills done and left, time to goal, and a progress bar. **Set goal** asks where to
  count from: the trip in progress (the default on a trip, so kills before you set the goal
  count), now, or a trip from the last 12 hours (that trip and every later one count).
  **Reset...** restarts a goal's count the same way. The clocks only run while you're fighting in the lair: after 30 seconds
  without dealing damage they pause (the idle time isn't counted) and restart on your next
  hit. **Pause** stops them straight away; it resumes when you press it again or, with
  **Auto-resume when I attack** on, when you next damage the boss.
- **Luck** (Trip tab, under the kill goal): uniques received vs expected with a luck tier, kills
  since your last unique, kills until the next unique is due on average (or how far past it you
  are, in red as Overdue; each kill is still the same chance), the rate and a count of each
  unique and the pet, laid out like the share card. The tier comes from the tail you're in:
  **DRY AS RUCK** in the driest 10% of players with as many kills, **Dry** in the driest 35%,
  **Lucky** and **LUCKY AS RUCK** the same on the lucky side, **On rate** otherwise, and
  **Too early to tell** until at least one unique is expected. The odds are exact, with every
  kill at its own rate. At the Theatre of Blood they're marked approximate (your chance is taken
  as an equal share of the team's), and the AS RUCK tiers wait for 3 expected purples. The eye
  icon collapses the card to the title row, which keeps the tier. Click **Last unique** (or the
  "Dry streak off?" link) to enter the kill count of your last unique from before you
  installed the plugin;
  the dry streak then counts from there until the plugin tracks a newer unique (**Last unique**
  shows its kill count). The dry streak and **Worst dry streak** go by your all-time kill
  count (RuneLite's Chat Commands), so kills done without the plugin, before or after you
  installed it, count too; only tracked kills that can't give a unique (Take-eggs) are left out.
  When RuneLite's Loot Tracker has no uniques beyond the ones with a known kill count (say your
  only unique, at KC 148), the kills before your first unique count as a dry streak too.
- **Trip:** the current (or last) trip's time, kills, average kill time, fastest kill (**Trip best**)
  and a live timer for the kill in progress (it counts from the boss spawning, like the
  game's "Fight duration", and shows the last kill's time between kills), plus loot value,
  costs, net profit and net GP/hr. The profit card's eye icon collapses it to just net profit
  and net GP/hr (green or red).
  Below it are the Loot, Supplies and Dropped boxes. Each starts collapsed to its header; click
  its eye icon to show the item grid (the plugin remembers which boxes you opened, and History
  cards share one setting per box). Loot's header shows **Loot** (the GE value of the
  trip's loot), **GP/kill** and the loot by category from the boss's drop table (for example
  Uniques, Resources, Eggs), the four largest first and the rest under Other; hover a category
  to see its items. Supplies' header shows the total and the cost of charges, runes, potions,
  food and anything else. In the item grids, uniques have a gold border and tarnished drops
  waiting to be polished have a dashed border.
- **History:** at the top, your tracked kills as bars for a **Week** or **Month** (a bar per
  day) or a **Year** (a bar per month), with arrows to step back through earlier periods, a
  heatmap of the year's days (darker squares had more kills), your kills today, this week,
  this month and this year, and your **Best day**: the most kills in one day this week, this month, this
  year and of all time. Hover a bar or a square for its exact count. Only kills the plugin saw
  have a date, so kills done without it aren't in these. Then a profit-per-trip chart (hover a
  bar for the trip's day, kills and net), **By month** once there are two months to compare
  (net profit per kill on top and supply cost per kill below for each of the last twelve
  months; hover a month for its figures), the trip count and net for the selected chip, then
  one card per completed trip, the newest 50 first (**Show more** adds older ones). Click a
  card to expand it, right-click to delete it.
  **Splits:** right-click a card and pick **Split uniques...** to split the trip's uniques
  between a number of people, you included (it starts at the trip's team size when that is
  known). A unique you got then counts for your share of its value, and each unique a teammate
  got pays you your share of its value, shown in the loot as coins, which is how a split is
  paid. Common loot stays yours as it dropped, and luck never changes: it's about what dropped
  for you. **Add a teammate's drop...** picks one of the boss's uniques and puts it on the
  trip's last kill at its price now; **Remove a teammate's drop...** takes one off. Only the
  item and its price are kept, never a name. The card shows what the split moved ("Split 4
  ways: +250M"), and split trips carry the **Split** tag. **Split team trips by default**
  (Configuration → Trips, off) marks a trip as a split between its team when it ends. No
  boss's drop broadcast has been confirmed in game yet, so teammates' drops are yours to add;
  check the numbers against your own.
  **Tags:** right-click a card and pick **Add tags...** to give the trip up to 8 tags of your
  own, separated by commas ("slayer task, max mage"). The **Trips** list at the top of the
  History tab then shows only the trips with one tag, and its charts follow it. The Lifetime
  tab always covers every trip. The list also offers tags the
  plugin works out itself: the mode, **Solo** or **Team of N** where the team size is
  known, and the trip's setup (see **Setups** on the Lifetime tab). Your tags are a column in the CSV export; they're never put on a share card.
- **Lifetime:** totals across all trips (net profit and net GP/hr from tracked trips, where costs are
  known), the Open-stomach / Take-eggs split, a note of when tracking began (the plugin only
  knows kills from after it was installed), and an **All-time** line with the boss's kill count
  and loot from RuneLite's own records ("All-time: KC 2 · 1.24M loot"). That line counts every
  kill on the account whether or not this plugin saw it: raids completed on the official
  client, or before the plugin was installed, are in it though the totals above (which need a
  tracked trip for time and costs) don't have them. Then:
  - **Drop chances:** Expected / Received bars for any unique, each unique and the pet,
    using your all-time kills and drops from RuneLite's Loot Tracker (and your kill count from
    Chat Commands) when available, otherwise the kills this plugin tracked. The tooltips give
    how dry you are and the kill counts of tracked uniques.
  - **All loot:** every drop, with a Tracked / All-time switch and the same header as the
    Trip tab's Loot box (the total, GP/kill and the categories). All-time is RuneLite's Loot
    Tracker record for the boss, at today's prices (with when the record starts); Tracked is
    every trip this plugin tracked, at the prices then.
  - **All supplies:** everything used across tracked trips, by category, and anything dropped
    and left behind. Both only go back to when tracking began (RuneLite doesn't record
    supplies, so there's no all-time count); **From** shows the kill count it started at.
  - **Eggs popped:** eggs popped per tier with their Pop option (anywhere, not just in the
    lair), pets from eggs, and your total pet chance from the eggs popped so far.
  - **Polish results:** what each type of tarnished item has polished into.
  - **Records** (from three trips with a kill): the most profitable trip, the highest net GP/hr
    on a trip (trips of 15 minutes or more), the cheapest trip per kill, the most kills in one
    trip, the longest run of kills without dying and the fastest kill. Click one to open that trip in
    History, where it carries a gold **Record** line.
  - **Net GP/hr on rate** (from 30 kills, or 10 raids, and an hour of fighting): what the boss pays
    per hour with average luck. Per kill it takes your ordinary loot as you've had it, adds each
    unique and tertiary at its drop rate times its price (for the mode, team size and loot
    choice of your last 100 kills) and takes off your supplies and death costs; then multiplies
    by your kills per hour. **Range** is how sure the ordinary loot is (95 times in 100).
    **Actual** is what the same trips made, and **Luck so far** the difference. All four use
    today's prices, so they can differ from the GP/hr in the totals, which uses the prices
    recorded at the time. Drops that can't be traded count as 0. Not shown where the drop rates
    aren't published.
  - **Setups:** your setups at this boss side by side, the best net GP/hr first: net GP/hr,
    kills per hour, cost per kill and the number of trips. A trip's setup is the weapons that
    at least 15% of its hits landed with, in alphabetical order ("Elder maul + Eye of Ayak"), so
    a spec weapon used a few times doesn't make a new one, and the charged, uncharged and
    ornamented versions of a weapon are the same weapon. A setup is listed from 5 trips or 30
    kills; the rest are added up under **Other setups**, and trips from before weapons were
    recorded under **Not recorded**. Click a setup to see its trips in History (it's one of
    the tags in History's **Trips** list). The card appears once there is something to compare. Only
    weapons are looked at: not armour, ammo, prayers or anything about the fight.
  - **Cost of dying:** deaths, the fees paid, and the supplies used on the attempts that ended in
    a death, from the kill before it to the death. For deaths from before this was recorded
    it's an estimate (the trip's supplies by the share of its time the attempt took) and marked
    "about". A trip with a death shows the same on its History card.
  - **Cost of the log:** how many of the boss's uniques you have (from the Collection Log page
    when it has been read), what the tracked trips have spent and the hours they took, and the
    value of the uniques those trips gave. Under it, a forecast for what's **still to get**:
    the kills by which half of players would have every missing unique (**Half finish in**) and
    the kills by which nine in ten would (**9 in 10 in**), with the hours and supplies those
    take at your tracked pace (from 10 kills). Each drop is taken at your chance per kill for
    the kind of kills you did lately; hover **Still to get** for the list. **Count the pet and
    extras** adds the pet and, once you've opened the boss's Collection Log page, its other
    empty slots that have a drop rate (a jar, an ornament kit); slots without one are named
    under **No rate for** and left out. It's a forecast of luck, not a promise: one player in
    ten takes longer than the second figure.
  - **Data:** export the shown boss's trips as CSV, export or import the account's full
    history (every boss) as JSON (imports only add trips you don't already have; exports from
    older versions import too; files over 50 MB are refused, and anything in a file that
    can't be read is left out), and clear the shown boss's history. Export file names include
    the date and time. Your history is saved when you turn the plugin off or close the client.
    If the history file can't be read, it's kept aside and the panel tells you its name.

The panel opens on the Trip tab automatically when you enter a tracked boss's area
(Configuration → Display → **Open panel on entry**; on by default). Which bosses do that is
your choice: Home → Bosses, and click a boss's icon to tick or untick it.

### How trips are counted

Nothing is tracked on Leagues, Deadman, beta or tournament worlds, which RuneLite keeps
separate records for. You've left a boss's area after about 2 seconds outside it (3 game
ticks), so a moment between rooms doesn't end a trip; the trip ends from when you stepped out.

For the Theatre of Blood (beta): a trip is one raid, from entering the Theatre until you're back
in Ver Sinhaza (by the vault's teleport crystal, a teleport, a wipe or logging out).

- A completed raid counts from the game's completion-count message, with its mode, the team
  size at the start and the game's total completion time (which is also the raid's PB). Only
  Normal Mode's messages have been seen in game: Hard and Entry Mode are taken to use the same
  wording with their own mode name (unverified).
- Loot is the reward from your chest, from the Loot Tracker's event. If you leave the vault
  without claiming it, it's added when you claim it from the chest by the Ver Sinhaza bank
  (the game loses it if you log out first).
- The pet (Lil' Zik) is recorded from the game's pet message inside the raid, or right as you
  claim the reward from the chest by the bank (unverified: no raid pet has been logged yet).
- Anything you get inside the raid is free: supply chest purchases and items you pick up.
  Only what you use beyond that is a cost, per dose for potions, so a brew bought from the
  chest costs nothing whether you drink it or not. Dropped gear (the salve amulet after
  Bloat) is never a cost; dropped potions and food count as used.
- Dying in a room costs nothing, and your deaths per raid are shown. If the raid ends in a
  wipe, the 100,000 coin reclaim fee is added.
- Purples are shown as yours / the team's. The team's come from the game's broadcast, which
  names only the item here; who got it is never stored.
- Luck: your chance per raid is the team's purple chance (1/9.1 Normal, 1/7.7 Hard) divided by
  the team size, which assumes equal contribution and no deaths. Entry Mode raids count for
  profit but not luck. For past raids from RuneLite's records, **Typical team size for past
  raids** (default 4) is used. The chips show All, Normal or Hard. RuneLite keeps one loot
  record for every mode, so its all-time numbers show under Normal (or Hard) only while you have
  no raids in the other mode; otherwise they show under All.
- **Team dry streak** (Luck card and Lifetime tab): raids since you last saw a purple from
  anyone in your team, starting from the game's own count ("You have completed 7 raids since
  you've seen any purple." when you enter the vault). It isn't your personal dry streak: a
  teammate's purple resets it, and Entry Mode raids count.
- The clock doesn't pause while idle during a raid; the time between rooms is part of it.

For the Fractured Archive (beta until its drop rates are published): a trip is one raid, from stepping through the Archive Door into
the Nexus until you're back in the lobby (a completed raid, a wipe, abandoning the raid, or
logging out). Spectating a raid from the Strategy board isn't a trip.

- Each challenge's clock starts at "Challenge started" (the Trip tab's live timer); the
  raid's time is the running total the game reports as each challenge completes. A completed
  raid counts from the game's completion-count message ("Your completed Fractured Archive count
  is: 3."), with the team size at the start and the game's total completion time.
- Loot is the reward from your chest in the vault, from the Loot Tracker's "Fractured
  Archive" event, read when you open it. A reward only exists for a completed raid,
  so if it arrives and no completion message was recognised, the reward itself records the
  completion (without a completion count). The pet is recorded the same way as at the Theatre.
- Quartermaster purchases with Supply Credits are free, like Theatre of Blood supply chest
  purchases: only what you use beyond them is a cost, per dose. Dropped potions and food count
  as used; dropped gear never does.
- Dying in a challenge costs nothing ("You will respawn when your party completes or fails the
  challenge"), and your deaths per raid are shown. If the whole team dies ("You failed to
  survive the Fractured Archive."), your items go to a gravestone in the lobby and nothing
  that vanished counts as a supply. The fee is recorded when you check the grave and the game
  says "Payment has been taken from your bank: 125,000 x Coins" (the amount is whatever the
  game charges: it's reduced until 5 completions).
- Abandoning the raid ends the trip as "walked out".
- Luck: Jagex hasn't published the drop rates yet, so the Luck and Drop chances cards show
  "No rates yet" and count your uniques (Rondache, Zorya's tome, Horn of Bran, Ascension
  crossbows, Obligator) and the pet without expecting any. Rates will be added once they're
  known.
- Potions drunk from a chugging barrel are counted a dose at a time from the game's drink
  messages, as at every boss.

For Vardorvis, Duke Sucellus, the Whisperer and the Leviathan (each its own boss in the
dropdown): a trip runs from entering the arena (the ritual site, the Duke's chamber, the
Whisperer's part of the Lassar Undercity including the shadow realm, the Leviathan's island)
until you teleport out or die. Stepping back out the way you came (the Stranglewood, the
corridor to the Duke, the approach to the Whisperer, the Leviathan's dock) pauses the trip for
the outside grace period, so walking out and back between kills keeps one trip.

- Kills come from the kill-count message, and loot from the Loot Tracker's event for the kill
  (the drop lands on the floor in front of you and the event lists it). Gold rings are
  recorded as loot, not uniques: they mark progress towards the vestige.
- The kill timer matches the game's fight clock: Vardorvis from your first hit on him (a miss
  counts), Duke Sucellus from "Duke Sucellus awakens...", the Whisperer and the Leviathan from
  the boss appearing.
- Supplies follow the usual rules. The mushrooms, powders, salt and poisons gathered in Duke
  Sucellus' chamber are never supplies, nor is the pestle and mortar taken from its table.
  The Whisperer's Blackstone fragment changing form isn't one either.
- Dying ends the trip. Your items go to a gravestone outside the instance. The fee is
  estimated the moment you die from what you were carrying, by the gravestone's rules (per
  stack at Grand Exchange value: free under 100k, 1,000 up to 1m, 10,000 up to 10m, 100,000
  above, 500,000 at most, half for ironmen, after the 3 items kept on death, 4 with Protect
  Item, none when skulled). A near-max setup pays the 500,000 cap. When you check the grave
  and the game says "Payment has been taken from your bank: ... x Coins", that amount replaces
  the estimate (the message is unverified for these graves: no death in the logs). Untradeable
  items are taken as free.
- Luck uses each boss's unique table (1 in 136, 90, 64 and 96 per kill): the vestige, the
  Soulreaper axe piece, the Virtus pieces and chromium ingots, which the OSRS Wiki lists as
  uniques. The vestige only drops on the third hit of its slot, so its luck is marked
  approximate. Awakener's orbs and quartz are tertiaries at the wiki's average rates; the
  one-off tablets aren't expected. Awakened kills are built from RuneLite's naming
  ("Vardorvis (Awakened)", three times the table rate) and have no chip until one is seen.
  RuneLite keeps one loot record per boss, so past awakened kills count at the normal rate.

For Vorkath: a trip runs from landing on Ungael until you leave or die; the dock in Rellekka
(where Torfinn's boat leaves from) is the waiting area. Kills come from the kill-count message and loot from
the Loot Tracker's event (the drop lands on the floor). The kill timer starts at your first hit
on him, which matched the game's fight clock within 1.2 seconds on the logged kills. Dying
sends your items to Torfinn for 100,000 coins: that fee is recorded at death, and the payment
message you get when collecting from him would replace it if it ever differed.
Luck: Dragonbone necklace 1/1,000, Skeletal and Draconic visage 1/5,000 each; Vorki 1/3,000;
Jar of decay as a tertiary. Vorkath's head is loot, not a unique.

For the Phantom Muspah: a trip runs from entering its icy cavern until you leave or die; the
Ghorrock corridor outside is the waiting area. The kill timer starts when the Muspah appears,
which matched the game's clock on both logged kills (it respawns 50 ticks after a kill). Dying
puts your items in a gravestone outside the instance, with the fee estimated at death as for
the Forgotten Four. Luck: Venator shard 1/100; Muphin 1/2,500; the Ancient icon and Frozen
cache are tertiaries. Ancient essence is loot.

For Yama: a trip runs from entering his domain (Travel on the Voice of Yama) until you
leave or die; the Chasm of Fire outside is the waiting area. The game calls kills "successes",
and those are read as kills. The kill timer starts 3 ticks after Yama appears, which matched the
game's clock on both logged kills. Dying is always dangerous: items go to a grave by the Voice of
Yama, with the fee estimated at death and replaced by the bank payment message when you check
the grave (as on both deaths tracked so far). Luck: each Oathplate piece 1/600, the Soulflame
horn 1/300 (any unique 1/120); Yami 1/2,500; the dossier as a tertiary. A Forgotten lockbox is pending
until you open it (anywhere, like polishing a tarnished drop), then counts as what was inside.
Duos weren't logged: there each player rolls their own loot at a chance scaled by their share of
the damage, which isn't counted yet, so every kill is taken as solo. Contracts aren't costed yet.

For the Doom of Mokhaiotl: a trip is one delve run. It starts when you enter the burrow's
lobby (or at "Delve level: 1" if you're already there after a claim or a death), each level
completed is a wave (the trip's unit, from "Delve level: N duration: ..."), and it ends when
you claim your rewards ("Claim and leave", which brings the Loot Tracker's "Doom of Mokhaiotl"
event; the loot goes on the last level), when you die, or when you leave. Dying sends you back
to the lobby with the run's loot forfeited: the trip ends there, the gravestone fee is estimated
at death and replaced by the payment message when you check the grave (the game reduces it by
75% until 20 delves; the estimate can't know that, the message does). The level clock starts 3
seconds after "Delve level: N" (within one tick on all nine logged levels). Luck uses each
level's own rates (Mokhaiotl cloth from level 2, Eye of Ayak from 3, Avernic treads from 4, Dom
from 6, rarer the shallower the level, "deep" from level 9) and is marked approximate. Open the
scoreboard in the lobby once and luck counts each level's completions from it, at that level's
rates, plus the levels tracked since. Until then, RuneLite's record counts claims rather than
levels, so each past claim is taken as a 7-level run. A unique the end-of-level screen showed
and a death took counts as received for luck, as at the Colosseum. No
kill-count message was seen, so there is no Chat Commands key. While a run is open, the Trip
tab shows **Estimated loot**: what the run holds (the value on the burrow's end-of-level
screen), the next wave's average loot, and what you'd have by wave 8 (past wave 8, one
more wave). The game doesn't show a level's loot in advance, so each level is an average:
common loot from your own claimed runs (a sample of claims until you have three) scaled by
the level's multiplier from the OSRS Wiki, the level's guaranteed Demon tears, and each
unique's chance at today's prices. It assumes you survive; it's never counted as loot and
isn't on share cards.

For Nex: a trip runs from passing the Ancient Barrier into her chamber until you leave it
(the altar's teleport, the barrier, another teleport, or dying). The bank lobby is the same
area of the map but isn't part of a trip, so going back to bank ends one. Each time the door to
the lobby takes Ancient essence, that essence is a cost of the trip that follows. Kills come
from the kill-count message, and your drop from the Loot Tracker's event (it lands on the
floor). The game splits each kill's loot pile by contribution and says what the whole pile
was ("Nex dropped: ..."), so the plugin keeps your share of it, and whether the game named you
the fight's MVP (the MVP cell; nobody else's name is kept). The kill timer starts with the
game's fight clock, 28 ticks after Nex appears. The team size is the most players in the
chamber during the fight, you included (counted, never named), so a teammate who leaves
before the kill still counts. Luck: the team's chance of a unique is 1/43
(each Torva piece and the Nihil horn 1/258, Zaryte vambraces 1/172, the Ancient hilt 1/516;
Nexling 1/500, taken as shared the same way), and yours is that times your share of the kill's
loot, which the game also uses for uniques; luck is marked approximate. Past kills from
RuneLite's records use **Typical team size for past kills** (Nex section, default 4) with an
equal share each. Not seen in game yet: a death (the reclaim chest's 100,000 coin fee is the
wiki's and is recorded at death), a private instance's fee, a unique.

For the Fortis Colosseum: a trip is one run. It starts when you enter the lobby (or at
"Wave: 1" if you're already there after a claim or a death), each wave completed is the trip's
unit (with the game's wave duration, timed from "Wave: N"; for wave 12 the game gives the whole
run's time, so Sol Heredit's fight is timed from his entrance), and it ends when you claim the
chest (the Loot Tracker's "Fortis Colosseum" event; the loot goes on the last wave), when you
die, when you leave, or when you log out mid-run, which loses the run. Dying sends you back to the lobby with the run's rewards forfeited: the trip ends
there, and the gravestone fee is estimated at death and replaced by the bank payment message
when you check the grave. While a run is open, the Trip tab shows **Estimated loot**: what the
chest holds (read from the between-waves screen, as the game shows it), the next wave's loot
(already rolled, and shown by the game before the wave), and **Upon completion**, what the run
would come to once wave 12 is cleared: those two, plus each later wave's average from the OSRS Wiki's loot tables at today's
prices (from wave 4 a unique comes instead of that wave's common loot, so each is counted once,
at its chance), plus Dizana's quiver on wave 12 at 4,000 Sunfire splinters (it can't be sold).
It's an average: most of the uniques' share comes from rare, costly drops, so a typical finished
run brings less. It assumes you clear wave 12; it's never counted as loot and isn't on share
cards.
Luck uses each wave's own rates (uniques from wave 4, Smol heredit on wave 12) and is marked
approximate. Open the scoreboard by the lobby's entrance (View-stats) once and luck counts its
"Waves Completed", shared out across waves like your tracked runs (the board has only the
total), plus the waves tracked since; waves in runs lost to a death count, as on the board.
Until then, RuneLite's record counts claims, so each past claim is taken as a full 12-wave run.
A unique the between-waves screen showed and a death took before you claimed still counts as
received for luck (the drop was rolled), though the Collection Log never has it; the Luck card's
"Lost a unique to a death before tracking?" link adds ones from before tracking.
Chat Commands' "sol heredit" count is wave-12 completions. Checked in game: deaths and their
fees, a full clear and its claim, and the scoreboard. Not seen yet: the gravestone fee after a
logout mid-run (the game takes it, the plugin doesn't record it yet).

For Phosani's Nightmare: a trip runs from drinking from the Pool of Nightmares until you
leave the dream (through the barrier, which works like walking out of the Maggot King's lair,
by teleport, or by dying). The trip starts once the pool's message or Phosani's Nightmare
herself has been seen, so a regular Nightmare fight never starts one. Several kills per trip
are normal. Loot comes from the Loot
Tracker's event (it lands on the floor), the kill timer counts like the game's fight clock
from when the Nightmare awakens, and Sister Senga's fee is recorded from the bank payment
message after you collect your items. Luck uses Phosani's rates (any unique about 1/111).

For the Maggot King:

- A trip starts when you enter the lair. It ends when you teleport out, die, walk out and
  don't come back within 5 minutes while staying just outside, or log out and don't return
  within 5 minutes (both grace periods are configurable).
- A trip without kills is kept if anything was dropped or lost, or if it used at least 1,000 gp
  of supplies or charges (a teleport out before the kill); History shows it as "No kills".
  Walking in and straight back out leaves nothing.
- A kill is counted from the game's kill-count message. Kill time comes from the game's
  "Fight duration" message.
- A kill is only created from the kill-count message or the Loot Tracker's loot, never from
  clicking the corpse, so clicking it again after an interruption doesn't add a kill.
- Loot includes items that overflow onto the ground, once you pick them up, unless the Loot
  Tracker already listed them. If the Loot Tracker reports a kill late, its loot replaces what
  was read from your inventory, so nothing is counted twice.
- Supplies are everything used up in the lair, across inventory, equipment, rune pouch and the
  ammo in a Dizana's quiver (moving ammo into the quiver costs nothing; firing it does).
  Potions are counted per dose, including a dose of each potion drunk from a chugging barrel
  (counted from the game's drink messages, since the barrel's doses never pass through your
  inventory). Items deposited or withdrawn at a bank inside a trip's area (the Fortis Colosseum's
  lobby) aren't supplies. Gear switches don't count, and worn gear is never a supply:
  a charged weapon running dry, Barrows gear degrading or a blood fury turning back into an
  amulet of fury costs nothing (its charges are costed as they're used). Ammo still counts,
  and so does jewellery that breaks, such as a ring of recoil. Putting darts, scales, blood
  shards, pages or runes into a charged item isn't a supply either. Eating part of a pie or
  pizza costs only the part eaten. Your own arrows, bolts or knives picked back up come off
  the supply line again. With **Count supplies used
  before entry** (on by default), food, potions and spells used in the 60 seconds before
  entering are added to the trip too, food eaten and potions drunk with the bank open
  included (spells cast in the same moment as a deposit or withdrawal aren't).
- Charges used during a trip count as supplies, counted from your attacks: Amulet of blood
  fury (one per damaging melee hit, priced from blood shards at 10,000 charges each), Tome
  of fire (one per fire spell, searing or burnt pages at 20 charges each, set by **Tome of
  fire pages**), revenant bows such as the Webweaver bow (one revenant ether per shot),
  Scythe of Vitur (one per attack unless every hit misses; a vial of blood and 200 blood runes
  per 100 charges), Tumeken's shadow (one per cast; 2 soul runes and 5 chaos runes each),
  Sanguinesti staff (2 blood runes a cast), Trident of the swamp (a death, a chaos, 5 fire
  runes and a Zulrah's scale a cast) and of the seas (the same runes and 10 coins), Eye of
  Ayak (a demon tear, or 2 death and a chaos rune, a cast: **Eye of Ayak charged with**) and
  the Toxic blowpipe (2 Zulrah's scales every 3 shots, plus the darts lost: an Ava's
  assembler or Dizana's quiver saves 80%, an accumulator 72%, an attractor 60%; the dart
  priced is set by **Blowpipe darts**) and the Crystal halberd (one per attack; crystal
  shards are untradeable, so it shows the count at 0 gp). This applies at every supported
  boss. The Sanguinesti staff, the tridents and the Crystal halberd haven't been checked
  against the game's own charge counts yet; the others have.
- Items you drop in the lair and don't pick up again are a "Dropped" cost. Items worth under
  100 gp each, such as empty vials, are ignored. Where a run starts in place (the Fortis
  Colosseum's arena, the Doom's lobby), an item dropped in the minute before the run starts
  belongs to that run.
- Gravestone moves paid to the aranei scout are recorded as death costs.
- Tarnished drops are pending until you polish them (anywhere, any time later). The
  result replaces the oldest pending drop of that type and is valued at the GE price then.
- **Loot alerts** (Configuration → Loot alerts) notify you for uniques, the pet, or any drop
  worth at least a set amount. Nothing is drawn on the game screen.
- **Screenshots** (Configuration → Screenshots, both off by default): after a unique or pet,
  wait a few seconds (**Wait before saving**, 5 by default) so the Loot Tracker and this panel
  have caught up, then save the share card (**Save share card**) and/or an image of the whole
  RuneLite window with the side panel that's open (**Screenshot the window**) to your
  screenshots folder, in the boss's folder under Boss Trip Tracker. Only the RuneLite window is captured, nothing
  else on your screen.
- Values are saved at the GE price at the time of the drop or use. If RuneLite's prices haven't
  loaded yet (or failed to load), items are recorded without a price and get the GE price as
  soon as prices load.
- **Value items at** (Configuration → Display) picks what the panel, share cards, the overlay
  and CSV exports show: **GE price then** (the saved price), **GE price today** (everything at
  today's prices, potions per dose and charges by what a recharge costs now; an item with no
  price today keeps its saved one), or **High alchemy** (loot at what High Level Alchemy gives,
  coins as coins, while supplies and fees stay at the saved GE price). **Automatic**, the
  default, is GE price then, and high alchemy on an ironman. A note under the boss dropdown
  says when values aren't the saved ones, and a share card's loot is captioned "Loot (today)"
  or "Loot (alch)". The saved history never changes: switch back and the numbers are as they
  were. With GE price then, the Lifetime tab can also show loot at today's prices (**Show
  today's value**).
- Hover a supply on the Lifetime tab for how much of it a kill takes on average.

### Death recap (paused)

A look back at the seconds before a death on a trip was built and is switched off for now, with
its settings hidden, until it has been thought through. Nothing is recorded for it. Recaps saved
by an earlier test build stay where they were and aren't shown.

### Data

History is saved per account in the folder
`~/.runelite/plugin-data/boss-trip-tracker/history-<account>/`: `account.json` (goals, egg pops,
polish results), one file of finished trips per boss and month (`<boss>/trips-2026-10.jsonl`) and
`open-trips.json` for a trip in progress. A save only writes what changed, and it's written in
the background, so the game never waits for it. A single-file history from an older version
(`history-<account>.json`) is moved into the folder at login, checked, and then kept as
`history-<account>.json.v5-backup-<date>` (the newest 3 backups are kept). If such a file turns up
beside a folder that already exists, the folder is never replaced: trips the folder doesn't have
are added to it and the file is kept as a backup. When an update adds to what is saved (as the
one bringing Nex did), the whole folder is first copied beside it as
`history-<account>.v<old version>-backup`, once. A save that can't be written (a full disk, a
read-only folder) is tried again until it is, with a warning in the panel meanwhile.

The plugin makes no network requests. Share cards and screenshots stay on your computer until you
paste or post them yourself.

## Credits

Built on the RuneLite client API. The on-screen box follows the layout of RuneLite's XP
tracker box (XpInfoBoxOverlay, BSD-2-Clause, Jasper Ketelaar and Anthony). The drop chances
card's Expected / Received look follows Speaax's Delve calculator plugin (BSD-2-Clause). The
Mokha Loot Tracker (Cameron Jewell, BSD-2-Clause) gave the idea of per-account JSON history and
per-dose supply tracking. No code from any of them is used; the code here is this plugin's own.

## License

BSD 2-Clause. See [LICENSE](LICENSE).

# Craft the Ages ideas

Work through the ten categories in the [development roadmap](../README.md#development-roadmap) one at a time. This list starts from Beta 3.1 Build 1.3. **Playtest** entries cover existing features and earlier reports that need another look. **Ideas** are options to discuss before building.

## Building Design

**Current review · [Inn Workshop 01](town-design.md#inn-workshop-01).** Build 1.28 opens up the dining rooms and brings drinks, meals and plate storage together. Review the new layout, visible cooking and shift change in a fresh workshop. Use [Working Taverns](working-taverns.md) as a reference when comparing tray loads, visible dishes and washing.

### Inn restaurant playtest notes

Use the [staffing and drinks guide](town-design.md#inn-restaurant-service) to compare the six seats in A1, twelve in B1 and twenty in C1. Record the plot ID and location in the Inn notes.

- [ ] Check the view from the dining room. Can guests see the cook take down a copper pan, work at the stone oven and plate a meal through the serving window?
- [ ] Follow a plate from the open shelves to the counter, tray, table, basin and back. Watch for a missing or duplicated plate as the stacks shrink and refill.
- [ ] Test the last clean plate with two orders waiting. Only one meal should use it. The next meal waits until a clean plate is available.
- [ ] Compare player and NPC orders. Does the server use the right vessel while the food cooks? Check the free water and compare C1's dinner menu with the evening bar.
- [ ] In B1 and C1, check that two servers can work different tables at once without claiming the same order. Move a tray or dispenser between orders and watch where the next server goes.
- [ ] Watch a loaded tray come back. Check whether the dishes stay visible in the basin while the server returns the tray and workers wash one dish at a time.
- [ ] Try a busy lunch across the shift change. Check that guests get every order once, the desk stays open and the next crew can reach the wash station. Observe whether B1 needs a dedicated dishwasher.
- [ ] Watch the final meal near 22:00. Note any unfinished orders or dishes left behind as the crew heads home across the street.

### How to review each building type

1. Generate the variants side by side in a Creative workshop and keep a clean copy.
2. Edit the layouts in game, save and quit. Describe any larger changes that would be easier to make in code.
3. Compare the edited save with the clean copy. Update the generator, including doorways, workstations, seats and NPC routes.
4. Walk through the revised buildings in a working town. Check entrances, stairs, headroom, furniture, signs and lighting. Watch staff and visitors at busy times and check for flicker with and without shaders.

### Town building checklist

Open [F7 → Buildings](town-design.md#building-design-checklist) to mark these entries and save your own notes. In Build 1.5, **Hospitality → Tavern** gives each [Workshop 01 plot](town-design.md#tavern-workshop-01) its own checkbox and notes. Use **Shared notes** for changes that apply to several layouts.

The current generator has **37 main building types** across all settlement sizes. Count each use once, including when two trades share a floor plan. Names, sizes, orientations, roof styles and repeat locations are variants. Check a type off when its layouts have been reviewed in a working town.

#### Hospitality · 2

- [x] **Tavern** — all 15 layouts reviewed and workshop changes integrated.
- [ ] **Inn** — review the three layouts, guest room walls and doors, stair landings, reception and [restaurant service](#inn-restaurant-playtest-notes).

#### Civic buildings and the watch · 8

- [ ] **Town hall** — check the cramped town clerk's desk, bookshelves and visitor access. Some signs say Guild Hall.
- [ ] **Courthouse** — check the magistrate's bench, public seating and center aisle.
- [ ] **Guardhouse** — check the watch desk, jail entrances and cell doors.
- [ ] **Barracks** — check the watch captain's quarters and the additional cells.
- [ ] **Bounty office** — check the clerk's counter, ledger and approach from the street.
- [ ] **Treasury** — check the teller's counter and secure storage.
- [ ] **Library** — check reading space and access between shelves.
- [ ] **Chapel** — check seating and bell tower access.

#### Retail shops · 8

- [ ] **Bakery** — check the oven, pastry display and room behind the counter.
- [ ] **Butcher shop** — check the smoker, counter and work aisle.
- [ ] **Greengrocer** — check produce displays and the route to the counter.
- [ ] **Florist** — check flower displays and access to any attached glasshouse.
- [ ] **General store** — compare shelf layouts in narrow and wide storefronts.
- [ ] **Apothecary** — check herb displays and the service aisle.
- [ ] **Bookshop** — check the book displays, lectern and counter.
- [ ] **Jeweler** — check whether the counter and chests make the trade easy to recognize.

#### Workshops and storage · 7

- [ ] **Blacksmith's forge** — compare the compact smithy with the side forge.
- [ ] **Carpenter's workshop** — check the workbench and access to the work shed.
- [ ] **Weaver's workshop** — check loom access and the side room where present.
- [ ] **Tailor shop** — check the cloth shelves, counter and private stairs.
- [ ] **Tannery** — check vats, drying racks and outdoor work space.
- [ ] **Brewery** — check casks, serving counter and stock access.
- [ ] **Merchant warehouse** — check storage aisles and the receiving counter.

#### Farms, fisheries and mills · 10

- [ ] **Farmhouse** — walk through the wheat to the farmer's cottage.
- [ ] **Smallholder's farmstead** — check the smaller house, garden plots and approach.
- [ ] **Livestock barn** — check the herder's aisle and cattle and sheep pens.
- [ ] **Stables** — check horse stalls, water and approach clearance.
- [ ] **Chicken coop** — check the enclosure and keeper's access.
- [ ] **Granary** — check hay storage and the central path.
- [ ] **Fishing hut** — check the landing and water channels.
- [ ] **Windmill** — check the sails, axle and access to the grindstone.
- [ ] **Watermill** — check wheel clearance and the water channel.
- [ ] **Sawmill** — check the log stacks, cutting area and entry.

#### Homes · 2

- [ ] **Townhouse** — compare residential rows, outskirts, roof shapes and balconies.
- [ ] **Merchant manor** — check the entrance hall, upstairs rooms and household routes.

The [town builder](../src/preview/java/ages/town/Mason.java) assigns 14 [core uses](../src/preview/java/ages/town/Plan.java), 22 occupied [district uses](../src/preview/java/ages/town/District.java) and a separate tavern use. The extra inn repeats the inn design. Cottage layouts are covered with their host building.

### Other structures and sites

Track these separately from the 37 main types. Some attach to another building, some require a funded project and others generate outside town.

#### Rooms and extensions

- [ ] **Living quarters and staff rooms** — check upper floors, rear doors, private stairs and office wings.
- [ ] **Study** — check where it joins the main building.
- [ ] **Glasshouse** — check windows, plants and the connection to the shop or farm.
- [ ] **Work shed** — check access from the main building and yard.

#### Public spaces and outskirts

- [ ] **Covered well** — check the roof, lamps and routes across the square.
- [ ] **Market stalls** — check the four rental spaces under the red and blue canopies.
- [ ] **Town notice board** — check signs, map access and standing room.
- [ ] **Sentencing platform** — compare the gallows and headsman's block.
- [ ] **Cemetery** — check the entrance, paths and markers.
- [ ] **Open timber gateway** — check approach roads and wagon clearance.
- [ ] **Homestead plot** — check the empty plot, deed marker and neighborhood access.
- [ ] **Gardens and greens** — check pergolas, fountains, orchards, benches and paths.
- [ ] **High street and courtyards** — check paired shop rows, side passages, rear stairs, wash yards and carts.
- [ ] **Road crossings** — check bridges, boardwalks, stairs and retaining walls.

#### Funded public works

- [ ] **Granary pavilion** — compare with the full granary.
- [ ] **Foundry pavilion** — check the work area and project site.
- [ ] **Guildhall pavilion** — distinguish it from the clerk's hall.
- [ ] **Wharf pavilion** — check how it fits its surroundings.

#### Beyond town

- [ ] **Wayside lodge** — wide shelter with an outdoor campfire.
- [ ] **Wayside shelter with smoker** — brick roof and campfire.
- [ ] **Wayside shelter with bookshelf** — birch framing.
- [ ] **Farm remnant** — shelter with abandoned fields.
- [ ] **Stone ruin** — broken walls and open roof.
- [ ] **Mine entrance** — check the descent and timber supports.
- [ ] **Wayside tent** — green canvas campsite.
- [ ] **Outlaw camp** — separate guarded canvas shelter.

These are descriptive names for the [wayside variants](../src/preview/java/ages/town/Wayside.java) and [outlaw camp](../src/preview/java/ages/town/OutlawCamp.java). The [public works](../src/preview/java/ages/town/Works.java) share a pavilion design. Enclosing walls, stone gatehouses and corner watchtowers belong to [older city layouts](../src/preview/java/ages/town/Ramparts.java). The stockade remains a [proposal](#town-square-and-sentencing).

### How the buildings fit together

- [ ] Walk the market square, streets, alleys and courtyards. Check that joined shops have usable entrances and clear service paths.
- [ ] Follow residential lanes into the outskirts. Check how homes, gardens and homestead plots meet the surrounding land.
- [ ] Recheck foundations, paths and trees on sloped terrain after changing building footprints.

### Future option · Hybrid construction

Keep using the current Minecraft town generator for the building workshops. A finer grid with individually placed beams, wall panels and floors alongside diggable terrain is an idea to revisit later. If we explore it, try a separate prototype first so the existing town layouts and workshop edits stay usable.

## From Sticks to Steel

- [ ] **Playtest** a first day in several biomes. Can a new player follow the journal from gathering sticks to a working smithy? Check the hint to use a stick on gravel for loose stones.
- [ ] **Playtest** ore access, especially exposed iron and coal at the bronze tier and nickel in fresh terrain. Compare mild steel repairs and tool steel recycling once diamonds are available.
- [ ] **Decide** how late-game progression should work in the town build. Strongholds are disabled, so there is no normal Survival route to the End.

## The Living Wilderness

- [ ] **Playtest** [wildlife](wilderness.md) populations over several seasons, herd recovery after hunting and encounters with travelers and outlaws when two players are nearby.
- [ ] **Playtest** [forest growth](forestry.md), felling and decay at normal speed. Recheck tree edges around buildings and roads for branches inside rooms and abruptly cut crowns.
- [ ] **Tree appearance.** Walk around a thin birch branch and check that the grain follows it through the tip. Look up through stacked oak leaves and pan past them with shaders on and off to check for flicker. Compare the silhouette of an oak, a spruce and a willow from the edge of a clearing.

## Merchants and Markets

- [ ] **Playtest** [specialist sales](commerce.md#selling-supplies), coin exchange, stock and budgets over several days. Recheck job delivery hours, smith stock and finding a rented stall.
- [ ] **Playtest** [inn rentals](commerce.md). Check who can enter and sleep in a rented room before and after dawn.
- [ ] **Playtest** [tavern service and games](town-design.md#tavern-games) with two players. Check invitations, refusal, seating, resignation, stakes, refunds, closing time and ordering during a game. Try two separate games and check that the clock pauses only while everyone is playing.

## A Place to Call Home

- [ ] **Playtest** plot sizes, boundaries, guest and helper permissions, revoked access and save recovery with two players on town plots and wilderness farms.
- [ ] **Playtest** [running a business](business.md#two-players) over several days. Check wages, supply shortages, profitability, simultaneous purchases, lease expiry and asset recovery.
- [ ] **Playtest** [farm life](living-world.md) through a winter. Check harvests, livestock care, food preservation and whether the farm remains viable through the season.

## Law and Order

The [town watch guide](law.md) covers the current charges, fines, jail terms, warrants, bounties and banishment rules. The following proposals build on those rules.

### Justice and Crime

#### Town square and sentencing

- [ ] Place a public stockade in the town center. A first-time offender facing a one-night sentence spends half an in-game day in the stocks instead. This includes petty theft, trespass or property damage, and simple assault. Repeat offenders serve the usual sentence. Simple assault still carries one night and murder retains capital punishment.
- [ ] Let people buy rotten cabbages and throw them at someone in the stocks. Possible details include a nearby vendor, harmless splatter, reactions from the crowd and a sign showing the offense and time remaining.

#### Thievery

- [ ] Expand theft beyond the existing bread and livestock cases. Give players a deliberate way to steal and let witnesses alert the watch. When a thief is caught, apply the same first-offense rule to eligible thefts.
- [ ] Explore pickpocketing, stealing displayed goods, burglary, selling stolen goods to a fence and NPC thieves pursued by guards.

#### Bounties

- [ ] Make fugitives harder to find by giving them places to hide or routes beyond the market well.
- [ ] Consider moving bounty contracts to the local watch and posting wanted notices outside the jail.

#### Community service

- [ ] Let players work off strikes in the town where they earned them. A clerk could offer unpaid jobs such as sweeping the market, repairing fences or delivering firewood. Show progress and remaining local strikes in the journal.

#### Decisions for playtesting

- Does serving time in the stocks add a strike? If service brings the count back to zero, does the town still remember a prior offense?
- How much work removes a strike? One proposal is three small jobs, two medium jobs or one large job, with a limit of one strike per in-game day.
- The third strike currently triggers banishment. Can a banished player take jobs outside town, and would reducing the strike count lift the ban?

## The Living World

- [ ] **Refine NPC behavior.** Watch residents and travelers move between homes, shops and taverns. Check crowded doors, chairs, shift changes, evening gatherings and the population at different hours.
- [ ] **Busy entrances.** At closing time, watch a tavern with a carpeted entrance from inside and outside. Check that staff and guests pass in both directions, friends chat off to the side and a player can still get through.
- [ ] **Crowd variety.** Compare a busy market on both LAN clients. Look for repeated faces or clothing among neighboring shoppers and staff. Reconnect and compare the same named residents.
- [ ] **Playtest** [relationships](town-life.md) across two players. Check that friendships, witnessed crimes, grudges and apologies stay personal after reconnecting.
- [ ] **Playtest** town growth as public projects finish, new plots open and residents fill vacancies.
- [ ] **Ideas** for later discussion include family trees and rivalries that develop between residents.

## Roads and Kingdoms

- [ ] **Inspect** [road connections](terrain.md) across ravines, forests and steep ground. Check merchant detours, bridges and gates with a loaded wagon.
- [ ] **Playtest** a full [freight trip](living-world.md#wagons-and-escorts) with two clients. Cross chunk boundaries, reconnect en route and verify cargo and payment at the destination.
- [ ] **Decide** how regional development should work beyond current trade. One option is to expand short escort jobs into full town-to-town caravans.

## The Age of Industry

- [ ] **Possible expansion.** Decide whether windmills and watermills should power machinery. Their moving parts are currently visual. Choose the first manufacturing process before defining machines or recipes.

## Sounds and Music

**In progress.** Make town and city soundscapes a highlight of the mod. A player walking from the market into a tavern should hear the street recede, pick up the room chatter and music, then hear the fire more clearly as they sit by the hearth.

- [ ] **Sound library.** Review the creator's `sounds` folder once it's ready. Use its organization to identify music, ambient loops and individual sound effects.
- [ ] **Town and city ambience.** Give markets, residential streets and interiors distinct sounds. Compare a busy afternoon with a quiet night in both a town and a city.
- [x] **Independent tavern controls.** Each player can [preview the mix](town-design.md#optional-local-music) and adjust music and ambience separately. The ambience slider covers the crowd, room sounds and hearth.
- [ ] **Tavern playlists.** Give each [style](town-design.md#tavern-workshop-01) its own music across all three sizes. Use the [shared playlist](town-design.md#optional-local-music) until a style has its own tracks.
  - [x] Alehouse · A1, B1, C1
  - [ ] Merchant's House · A2, B2, C2
  - [ ] Stone Taproom · A3, B3, C3
  - [x] Games Hall · A4, B4, C4
  - [ ] Garden Tavern · A5, B5, C5
- [ ] **Fireplaces.** Replace the existing crackle with a separate recording when available. Keep it anchored to the actual hearth and let it fade with distance. Check that rooms without a fireplace stay free of fire sounds.
- [ ] **Playtest the mix.** With two players, walk from the street to the bar, sit near the fireplace and return outside. Listen for abrupt changes, doubled effects or chatter that drowns out the music. Check that each player's volume settings stay independent.
- [x] **Shared resource pack.** Build 1.8 renames `Craft the Ages Tavern` to `Craft The Ages`. [LAN sync](multiplayer-update.md#optional-packs-on-your-home-network) enables it automatically on the receiving computer. With Build 1.11, joining a sharing LAN host downloads missing or changed release assets and reloads the sound pack in the same session. Block definitions and default visuals stay in the mod.

---

**Across categories**, use two computers to check [updating, LAN pack transfers and clock settings](multiplayer-update.md), then reconnect to the same world. Recheck visuals and performance with the usual resource packs, shaders and distant terrain.

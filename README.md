# Craft the Ages
## From Sticks to Steel

**A medieval survival and progression mod for Minecraft Java Edition 26.3 on Fabric.**

Your first workshop might be a hole in the sand. Light a campfire, cover it with sand, and watch the smoke rise. When the smoke stops, dig up the charcoal. That handful of fuel will cure the clay furnace you need to smelt your first copper.

Many days later, you might supply a town with tools from your own smithy. Or you might still live beside that first campsite, with a garden, a few sheep, and a furnace capable of producing tool steel. Both are full paths through the game.

> **Playable alpha · 0.2.0-alpha.5 · Metallurgy**
> The second build adds tin, nickel, furnaces, forging, armor, bookbinding and tool steel recycling. Press **J** for discoveries or **F7** for the optional in-game playtest checklist. Start a new world for ore generation. The default build keeps vanilla structure generation.

> **[Session 3 · Town Life 0.3.0-preview.17](docs/commerce.md)**
> Track deer through meadows, watch bears hunt in the woods and bring wild hides to a tanner. Outlaws guard camps well outside town. [Explore the wilderness](docs/wilderness.md) for recipes, a test location and the 12-nickel capture reward. Camps need new chunks. Wildlife can return to familiar terrain.
>
> Open **Map** at the well to find a shop or gate. Meet travelers, rent a numbered stall and turn in work at the board after closing. Visit the [market](docs/commerce.md) or follow the [city tour](docs/settlements.md). Press **J** for discoveries, warrants and your current hunt. Press **F7** for [nine player evaluations](docs/commerce.md#in-game-checklist) covering wildlife, town routines, plots, travel and independent survival. **Automated results** shows 32 release checks. All 48 checks and your saved notes remain available under **All sections**. Click the turquoise coordinates or choose **Travel** to reach any tour stop, including those on hidden checks. Restart Minecraft. Preview 10–16 towns keep their layout. Explore fresh terrain for larger plots, numbered signs, merchandise displays and new living quarters. Build with `./gradlew -PtownPreview build`. Vanilla structures are disabled in every dimension, including strongholds.

![Walled city on the water, seed 777777](docs/preview/greenCity.png)

**[Metallurgy guide and new recipes](docs/metallurgy.md)** · [First night and settings](docs/primitive-survival.md) · [Build from source](docs/primitive-survival.md#building-and-testing)

![Primitive survival items](docs/field-kit.png)

[First night](#the-first-night) · [Ages](#progression-through-the-ages) · [Metalworking](#the-workshop) · [Journal](#the-adventurers-journal) · [Towns](#life-in-a-medieval-town) · [Roadmap](#development-roadmap)

## The first night

Craft the Ages gives players more time in the early game and more to do with it. The default is **20 minutes of daylight and 10 minutes of night**, with configurable lengths. Your first decisions are where to camp, how to get a fire going, and whether to spend your remaining daylight on shelter or supplies.

1. **Gather sticks and stones.** Break leaves by hand for sticks. Dig gravel with a stick to collect loose stones. If gravel proves too scarce in early playtests, we'll try loose stones scattered across the ground.
2. **Make a stone axe and shovel.** Wooden tool and weapon recipes are disabled. Primitive tools fit in the inventory crafting grid. A stone shovel improves your chances of finding flint in gravel.
3. **Work the wood.** A stone axe can cut softwoods such as birch. Combine the axe with a log to get two planks. A copper axe doubles the yield to four. Bronze opens up hardwoods.
4. **Light a fire.** Campfires start unlit. Use a flint-and-stone fire starter to light one for cooking and warmth. A second campfire buried in sand can produce charcoal.
5. **Prepare food and bedding.** Process animal carcasses at a crafting table with a reusable knife. Sheep provide wool blankets, while shearing supplies wool blocks. Combine tall grass and a blanket to make a straw bed.

A reusable **straw bed** needs a nearby lit campfire or shelter. A cave, a cabin, or a portable cowhide tent can give you a place to sleep. The tent has room for a bed, storage, and a designated campfire spot. A permanent bed takes three planks, three wool blocks, and a blanket, and can be used without a warmth or shelter check.

## Progression through the ages

Each discovery changes what you can gather or make. The advancement system records milestones such as crafting your first stone tool, smelting copper, and producing your first alloy.

| Milestone | What it opens up |
| --- | --- |
| Primitive stone | Softwood, basic farming, clay gathering, and copper mining |
| Copper | A copper anvil, more efficient woodworking, and tin mining |
| Bronze | Hardwood, coal, and iron ore. Break solid stone into loose stones |
| Iron | Harvest cobblestone, mine nickel, and build advanced workstations |
| Mild steel | Mine diamonds and maintain durable equipment at the anvil |
| Tool steel | Diamond-speed mining, metal recycling, and enchantment recovery |
| Diamond and netherite | Longer-lasting equipment and late-game progression |

The order matters. **Charcoal bridges the gap before coal mining.** It lets you cure a clay furnace and fire the bricks needed to alloy copper and tin. Once you have bronze equipment, you can mine the mineral coal needed for iron and steel.

### Tool balance

| Material | Target durability | Mining speed |
| --- | ---: | ---: |
| Primitive stone | 60 | 3 |
| Cobblestone | 100 | 4 |
| Copper | 120 | 4.5 |
| Bronze | 180 | 5 |
| Iron | 250 | 6 |
| Mild steel | 650 | 7 |
| Tool steel | 1,000 | 8 |
| Diamond | 1,561 | 8 |
| Netherite | 2,031 | 9 |

Cobblestone tools give established players a cheap option for everyday work. Tool steel matches diamond's mining speed so a well-supplied smithy stays useful long after the first diamond discovery.

## The workshop

![Metallurgy items and furnace textures](docs/metallurgy.png)

### Furnaces and fuels

| Workstation | Purpose |
| --- | --- |
| Clay furnace | Cure it with charcoal or coal, then smelt copper and tin or fire clay bricks |
| Brick furnace | Alloy bronze, smelt iron, and produce mild steel |
| Stone furnace | Cook food |
| Blast furnace | Smelt iron quickly using coal |
| Reinforced furnace | Combine up to three ingredients for advanced alloys and recycle steel scraps |

Wood can fuel early copper, tin, and bronze production. Firing bricks takes charcoal or coal. Iron and steel production require mineral coal for heat. Only mineral coal can be ground into coal dust with a mortar and pestle.

| Alloy | Ingredients | Workstation |
| --- | --- | --- |
| Bronze | Copper + tin | Brick furnace |
| Mild steel | Iron + coal dust | Brick furnace |
| Tool steel | Mild steel + coal dust + nickel | Reinforced furnace |

### Forging and assembly

Both anvils are permanent. The **copper anvil** costs seven copper ingots and supports copper, bronze, and iron. The **iron anvil** adds both steel grades. Select a component from a recipe list, forge it from ingots, then fit a handle at the crafting table. Armor comes directly from the anvil.

Equipment includes pickaxes, axes, shovels, hoes, knives, swords, spears, and full armor sets. The primitive club takes the place of conventional stone and cobblestone swords.

Anvils also handle renaming and eligible repairs. Field repairs are unavailable. The smithing table keeps its familiar role in armor trims and netherite upgrades.

### Two ways to keep steel useful

**Mild steel** is easy to maintain. The repair rate is half an item's durability per ingot at an iron anvil, with no XP cost or escalating penalty.

**Tool steel** cannot be repaired or receive Mending. At zero durability it breaks into stackable scraps. Each scrap yields one mild steel ingot in the reinforced furnace. Add fresh nickel and coal dust to refine the metal again, or use the recovered mild steel for another project.

For example, a worn-out enchanted tool steel pickaxe returns **three scraps and one bound enchantment book**. The scraps can become anything. The book holds the original enchantments and can only be applied to another tool steel pickaxe. You can keep a spare pickaxe ready and recycle the old metal later.

### Enchanting

Use the enchanting table normally for randomized enchanting. Crouch and use it to apply or combine books and restore bound enchantments. Place the target in hotbar slot 1 and the book in slot 2. Bookshelves determine access to stronger enchantments, giving players a reason to build a library. The grindstone handles disenchanting.

## The Adventurer's Journal

The journal starts blank. As you experiment, its pages fill with recipes, sketches, and hints about the next discovery. Picking up a stick might reveal your first clue.

> I could use this as a handle. Perhaps I can loosen a few stones from a patch of gravel.

Discovering copper introduces clay furnaces. Forging a copper pickaxe gives you a reason to look for tin. Later chapters record settlements, people, contracts, property, and local standing. A personal timeline preserves milestones from the first campfire to the opening of a shop.

The journal should help a player learn every essential process in the wilderness. Towns and libraries offer additional ways to discover the same knowledge.

## Life in a medieval town

The first settlements can appear 1,600 blocks from the world generator's spawn origin. Look for hamlets, villages and market towns nearby. Boroughs can appear from 3,400 blocks out and walled cities from 5,000. Each town starts with a terrain survey. Streets bend around slopes, and buildings face their approach paths. Macaw’s Roofs, Doors, Windows, Lights and Furniture supply optional details. Vanilla blocks fill in when those mods are absent.

Residents have 36 roles with distinct clothing, beds and daily routines. Right-click a merchant at work to trade. Use **Talk** to say hello. Day visitors browse shops and buy common goods. After work, residents stroll along the streets and turn to face nearby neighbors. Later, some walk to the tavern or a nearby bench before going home. Visit the [market square and chapel](docs/town-preview.md) or follow the [city tour](docs/settlements.md) past the watermill, apothecary and courthouse. The [market guide](docs/commerce.md) covers daily jobs, shops, lodging, homesteads and player stalls. Select **Law** at the board or speak to the watch to [check warrants, surrender or take a bounty](docs/law.md).

**Town size determines what a shop can stock. Personal advancements determine what you can buy.** Early goods through bronze are open where stocked. Advanced equipment requires the relevant discovery. Buying a finished item won't award a manufacturing milestone.

### A working economy

- **Earn coins through trade.** Sell goods to businesses, complete contracts, or take a job. Players cannot mint currency. Ten nickel coins equal one gold coin.
- **Supply a business.** A farmer sells wheat to a miller, a baker buys flour, and the tavern buys bread. Local stock and purchasing budgets give merchants a reason to seek regular suppliers.
- **Settle down.** Buy a residential plot and build a home. Rent a stall to sell goods to neighbors and local businesses. Taking over an existing workshop is a later goal.
- **Keep traveling.** Rent a bed, check the notice board by the well, and compare prices in neighboring towns. Each market has its own supply and local prices.

In multiplayer, friends could run neighboring businesses and share building permissions. A player living alone in the woods can still reach every technological age independently.

### Neighbors, reputation, and local law

Residents have assigned beds and workplaces. Future updates can give them memories of important interactions, so a smith might recognize a regular supplier.

The town watch keeps local warrants separate from delivery standing. You can be wanted in one town and welcome in another. After a minute, a traveling bounty hunter can follow you across the Overworld. Other players can also take your case from the issuing town’s notice board.

Petty theft carries one night in jail. Livestock theft carries two because losing an animal can cost a family its livelihood. Assault carries three nights, the maximum. The preview handles a murder conviction by returning you to the world starting point without changing your inventory, bed or property. See the [playtest guide](docs/law.md) for the current rules and limitations.

### A quieter wilderness

Survival, craftsmanship, and community take priority over frequent combat. The preview reduces vanilla monster spawning under open sky. Outlaws warn approaching travelers and stop pursuing them beyond the camp. Future work includes regional travel and abandoned ruins. A proposed peaceful option keeps hunger and food preparation relevant.

## Development roadmap

The work is grouped into four main builds, followed by focused fixes and balance passes. The themes below span those builds.

1. **Primitive Survival** — gathering, camp life, shelter, early equipment, a quieter Overworld, and the journal. First alpha available.
2. **From Sticks to Steel** — ores, furnaces, alloying, equipment, anvils, enchanting, and recycling. Second alpha available.
3. **Civilization and Commerce** — five settlement sizes and 36 resident roles are available in the [settlements preview](docs/settlements.md). The [commerce preview](docs/commerce.md) adds 27 trading roles, daily work, shared stock, rooms, deeds and player stalls. The [town watch](docs/law.md) adds local law, custody and bounty contracts.
4. **The Living World** — [the first wildlife and camp encounters](docs/wilderness.md) are playable in Preview 15. Plans include deeper NPC routines, expanded law and reputation, regional travel, and multiplayer integration.

Mechanical industry is a potential later expansion.

| Phase | Focus |
| --- | --- |
| **From Sticks to Steel** | First-night survival, the journal, metallurgy, equipment, advancements, and recycling |
| **The Living Wilderness** | Wildlife, travelers, and configurable encounter frequency |
| **Merchants and Markets** | Settlement generation, shops, currency, and trade |
| **A Place to Call Home** | Land ownership, professions, and player-run businesses |
| **Law and Order** | Local reputation, property rules, courts, jail, and bounties |
| **The Living World** | Deeper NPC routines, relationships, and growing settlements |
| **Roads and Kingdoms** | Intertown commerce, travel, and regional development |
| **The Age of Industry** | Mechanical power and advanced manufacturing |

### First playtest questions

- Can players find gravel, softwood, and shelter within the first day across different starting biomes?
- Can a bronze-age player reach enough exposed iron and coal before they can harvest cobblestone?
- Do mild steel repairs and tool steel recycling remain worthwhile after diamonds become available?
- Can a player follow the journal from a blank page to a working smithy without an external guide?

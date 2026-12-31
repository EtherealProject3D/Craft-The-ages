# Craft the Ages · Settlements and city tour

**0.4.0-beta.3.1-build.1.22 · Fabric · Minecraft Java 26.3**

For **Beta 3.1 Build 1.22**, start with the [Superflat town tour](town-design.md). It has five settlement sizes and a walkable catalog. New terrain can support shared market walls, separate taverns, additional inns and residential lanes that open onto the countryside.

**Earlier world generation.** The fixed ordinary-terrain stops in this guide refer to earlier layouts. Existing settlements retain their surveys. For a new world use the [terrain field guide](terrain.md) and F7 → Travel → Locate. New town sizes, plots and addresses can differ.

**World selection** — The fixed coordinates here use ordinary terrain with ReTerraForged switched off. For Foxhill and Oakhill use the [ReTerraForged tour](terrain.md).

![City gate beside the water](preview/gate.png)

Preview 15 adds [wildlife and outlaw camps](wilderness.md) to the countryside. Preview 14 introduced a map, clock, visitors and shop displays alongside [law enforcement and bounty contracts](law.md). The [market guide](commerce.md) covers trade, work, lodging, homesteads and player stalls. Restart Minecraft and revisit a Preview 10–17 town for the interfaces, access rules and visitors. Generate fresh terrain for new furnishings, signs, larger plots and living quarters. Existing buildings stay as built.

For the tour seed, press **F7 → Travel** to reach the city, east gate, hamlet, village and other checklist stops. See [teleport links](commerce.md#teleport-links) for permissions and starting mode.

## Beta 1 land and neighborhoods

Find open deeds with `/ages land`. The initial targets are 1, 2, 3, 5 and 7 homesteads in ascending settlement order. Two more can open through [public projects](beta-1.md#homesteads-and-public-works). This land supplements the original survey counts below. Check the barn, hen house and butcher near the outer farm. Open the board map for the exact doors in your world.

The windmill and watermill in new layouts have moving sails and paddles. Look for clearance at the walls and axle from both sides. These animations do not drive machinery. Existing preview mills keep their block-built wheels and sails.

## Getting around Birchwick

At the board beside the well, choose **Map**. Select a row to move the red marker. Blue marks the well. North is up. Click **Next** for more shops, stalls and plots. The map comes from the original survey, so later player construction will not appear.

![Town map and directory with the east gate selected](preview/townAtlas.png)

The four city gates are at the ends of the roads, about 70 blocks from the square. On the tour seed try these in Spectator.

| Gate | Command |
| --- | --- |
| East | `/tp @s -6787 64 77` |
| South | `/tp @s -6853 74 141` |
| West | `/tp @s -6925 71 70` |
| North | `/tp @s -6850 64 3` |

The clock at the top of the HUD shows the Overworld time. Noon is 12:00. Watch for shoppers near the market during the day. At 16:00 the regular shift ends. Neighbors wander, pause to face one another, find seats and go home. Visitors leave by 18:30. They are separate from the permanent household counts below.

In new towns, look for a grocer's loft over the shop. A weaver with a side wing also sleeps upstairs. The florist can commute from a separate townhouse if one is within 42 blocks. Other workers still sleep on site. The new bakery has a counter and framed samples. Shop displays are decorative and independent of available stock.

## Find all five sizes

Restart Minecraft. Use a **new default world**, seed **`777777`**, with commands allowed and **Generate Structures** on. Run `/gamemode spectator` and `/time set noon`. Let the terrain load before moving. Change to Creative on a clear street before opening doors or talking to residents.

| Settlement | Original survey range | Tour stop on this seed | Overhead view |
| --- | --- | --- | --- |
| Hamlet | 6 | Six original households | `/tp @s 1385 112 -1446 155 44` |
| Village | 8–12 | Smaller trades and gardens | `/tp @s 1369 107 1114 155 44` |
| Market town | 15–21 | Eastern town with the [Preview 5 buildings](town-preview.md#preview-5-building-tour) | `/tp @s 1736 100 195 -40 34` |
| Borough | 26–32 | Larger group of workshops and homes | `/tp @s 4793 107 74 155 44` |
| Walled city | 41–44 | Full prototype set, 41 residents and four gates | `/tp @s -6839 109 106 155 44` |

The board by the well shows the size and occupied or reserved plot count. A shared wheat garden, the board and fortifications are outside that count. The original six workers meet at the well after work. Other residents step outside their own doors.

Centers start at least 1,600 blocks from the generator’s spawn origin. Nearer sites can be hamlets, villages or market towns. Boroughs can start at 3,400 blocks and cities at 5,000. The seed selects a size within those limits. Ground that cannot support enough connected plots for that size is skipped. Existing saved settlements keep their layouts.

![A six-household hamlet among the birches](preview/hamlet.png)

## Evenings in town

In the tour city, start at `/tp @s -6856 85 72`. Run `/time set 10500` to watch people leave work. Then run `/time set 11200` and allow about 15 to 20 seconds for the walk. Keep the area loaded. Try these views in Spectator.

| Tavern tables | Street bench beside the butcher |
| --- | --- |
| ![Residents at the tavern tables](preview/taproom.png) | ![Two residents on a street bench](preview/benchBreak.png) |
| `/tp @s -6861 69 88 145 10` | `/tp @s -6827 65 74 125 9` |

From tick 11,000 until 12,500 a rotating group from the square looks for tavern tables. Other residents favor street benches and garden chairs close to their break spot. The innkeeper keeps the usual walk to the well. In the cherry garden, try `/tp @s -6845 74 131 90 9`. Who sits where depends on the day, open seats and accessible paths.

Residents reserve one place while walking over and check again before sitting. They give up if you take the seat or the route stays blocked. People without a reachable seat spend their break standing. Only generated public seating locations qualify. Private furniture, bar stools and chairs placed elsewhere are outside this routine.

Once guests are seated, try `/time set 11800` for supper. Run `/time set midnight` to see residents stand up and walk home, then `/time set noon` to see them return to work.

## Preview 10 streets and gardens

The tour city has seven new studies, three open work sheds and one glasshouse. These are additions to existing plots. The planner looks for dry, gently sloping space alongside or behind a building. If neither fits, the building keeps its original footprint. Gardens, lanterns, carts and seating use spare ground outside the paths. Their number and placement depend on the terrain.

| Preview 9 | Preview 10 |
| --- | --- |
| ![City before the gardens](preview/skyline.png) | ![City with new wings and planted areas](preview/greenCity.png) |

### Try the seats

On the street by the butcher, face a wooden chair and right-click with an empty hand in Creative or Survival. Use your sneak key to stand up. Try the same thing at an oak table in the cherry garden. Macaw's Furniture 3.4.2 provides individual chairs and stools. A group of three spruce chairs serves as a street bench. Look for more chairs inside the chapel, courthouse and town hall. Without the furniture mod, residents sit on the generated spruce stair seats. Players need the furniture mod to sit. With Macaw’s chairs, the chapel and court have wider aisles. Residents route around chairs on the way to the square.

| Cherry garden at noon | Garden at dusk |
| --- | --- |
| ![Oak chairs and tables under the cherry tree](preview/cherryGarden.png) | ![Lanterns along the hedge](preview/gardenDusk.png) |
| **Street seating** | **The lane beside the courthouse** |
| ![Spruce chairs by the butcher](preview/streetSeats.png) | ![Wash line and lantern post](preview/courtLane.png) |

### Visit the new spaces

Enter the commands below in Spectator. Switch to Creative on clear ground before trying a chair. For a second pass in the evening, run `/time set 12900`.

| Destination | Command | What to try |
| --- | --- | --- |
| Street seating | `/tp @s -6833 67 75 -160 20` | Take a seat and check the view across the lane. |
| South garden | `/tp @s -6856 78 132 -98 20` | Walk through the hedge opening to the tables under the cherry tree. |
| Townhouse wings | `/tp @s -6897 78 55 125 24` | Compare the new wings against the taller houses. |
| Reading room | `/tp @s -6911 67 37 -90 11` | Turn around and walk back into the house. |
| Glasshouse | `/tp @s -6903 68 26 -126 18` | Follow the potted plants back to the farmstead. |
| Covered work shed | `/tp @s -6899 72 53 60 22` | Follow the opening into the carpenter's workshop. |
| Wash yard | `/tp @s -6858 75 100 153 17` | Find the wash tub and drying line by the courthouse. |
| Handcart | `/tp @s -6807 66 77 -158 14` | Check the clearance between the cart and the road. |
| Fountain | `/tp @s -6843 66 30 -150 16` | Look for water escaping the stone rim. |

![Studies projecting from the townhouses along the west wall](preview/sideRooms.png)

| Inside a new study | Farmstead glasshouse |
| --- | --- |
| ![Desk and shelves in a new side room](preview/study.png) | ![Glass roof over the flower benches](preview/glasshouse.png) |

The sheds, wash lines and carts are scenery. The garden tables do not offer food service, and sitting at a table does not start a trade. Natural slopes and cave mouths can remain beside a building. Watch your footing near the glasshouse on this seed.

## Preview 9 architecture

The same camera faces the waterfront on seed `777777`. Compare the upper left row of houses, the merchant mansion at the right and the masonry gables near the market.

| Preview 8 | Preview 9 |
| --- | --- |
| ![Original city](preview/city.png) | ![Updated city](preview/skyline.png) |

Townhouses cycle through four designs. Look for a steep gable with white walls, a brown house with a dormer, a brick house with a stepped gable and a sandstone house with a hipped roof. The treasury has a fifth roof shape with a stone parapet and battlements. Shops share some of these designs. Look for the display beside each entrance to identify its trade.

The new details use Macaw's Lights, Windows, Roofs and Furniture where available. Each has a vanilla alternative. The layout and routes are the same with or without those mods.

### Five stops for the architecture tour

Use Spectator for these views. The last command takes you inside a furnished townhouse.

| Place | View | What to check |
| --- | --- | --- |
| West wall | `/tp @s -6900 82 58 127 24` | Compare roof heights, chimneys and plaster along the row. |
| Merchant mansion | `/tp @s -6849 72 32 -136 17` | Look for a lantern on the cupola, shutters and balcony planters. |
| Carpenter and tailor | `/tp @s -6907 71 75 -174 7` | Look for timber and cloth beside the doors. |
| Bookshop | `/tp @s -6842 70 37 -90 15` | Follow the stone steps of the gable above the striped awning. |
| Townhouse study | `/tp @s -6915 73 65 -144 12` | Walk from the desk past the stair railing to the balcony. |

| Townhouse row | Merchant mansion |
| --- | --- |
| ![Houses by the west wall](preview/townhouses.png) | ![Merchant mansion with a cupola](preview/mansion.png) |
| **Bookshop** | **Upstairs study** |
| ![Stepped gable and book display](preview/bookshop.png) | ![Townhouse sleeping loft](preview/loft.png) |

<details>
<summary>Compare the carpenter with and without Macaw's mods</summary>

| Copied Fabric profile with resource packs | Fabric with vanilla materials |
| --- | --- |
| ![Carpenter with Macaw's roof and lantern](preview/workshop.png) | ![Carpenter with vanilla stairs and lantern](preview/workshopVanilla.png) |

</details>

## Walk the city

Start at the waterfront gate, cross into the city, then visit the notice board by the well. Look for the signs beside the new doorways. Use the commands below to jump to individual entrances.

| Shared structure | Look for | View |
| --- | --- | --- |
| Gatehouse | Two towers flanking the entrance | `/tp @s -6767 72 80 99 12` |
| Watchtower | Enter from the inside corner and climb the ladder | `/tp @s -6769 85 -9 45 27` |
| City walls | The stone perimeter follows changes in elevation | `/tp @s -6780 96 85 90 30` |
| Public notice board | The settlement size and plot count | `/tp @s -6859 67 71 10 7` |

### Shops and workshops

| Building | Resident | Look for | Entrance |
| --- | --- | --- | --- |
| General store | Shopkeeper | Green awning, shelves and a produce counter | `/tp @s -6849 65 13 90 8` |
| Carpenter’s workshop | Carpenter | Log stacks and workbench | `/tp @s -6906 68 70 180 8` |
| Tannery | Tanner | Outdoor soaking vats and a drying rack | `/tp @s -6800 66 79 0 8` |
| Tailor | Tailor | Cyan awning, cloth and loom | `/tp @s -6897 68 70 180 8` |
| Apothecary | Apothecary | Purple awning, potted plants and brewing stand | `/tp @s -6853 75 125 90 8` |
| Jeweler | Jeweler | Yellow awning and amethyst display | `/tp @s -6807 69 90 0 8` |
| Bookshop | Bookseller | Brown awning and stock shelves | `/tp @s -6836 65 37 -90 8` |
| Merchant warehouse | Storekeeper | Loading canopy and stacked barrels | `/tp @s -6905 72 77 90 8` |

![General store with produce under a green awning](preview/storefront.png)

The [earlier apothecary](preview/apothecary.png) and the farm, mill and homestead images below show the Preview 8 versions for comparison.

### Food and industry

| Building | Resident | Look for | Entrance |
| --- | --- | --- | --- |
| Chicken coop | Poultry keeper | Two gated runs and a hen house | `/tp @s -6849 65 13 -90 8` |
| Granary | Grain keeper | High ceiling and hay storage | `/tp @s -6816 67 75 180 8` |
| Brewery | Brewer | Casks, hanging chain and vats | `/tp @s -6853 73 112 -90 8` |
| Fishing hut | Fisher | Planked landing between two water channels | `/tp @s -6849 65 33 90 8` |
| Watermill | Water miller | Wooden wheel, millrace and grindstone | `/tp @s -6853 65 51 90 8` |
| Sawmill | Sawyer | Open log yard and cutting bench | `/tp @s -6813 67 77 0 8` |

| Farmstead between the fishing hut and the store | Watermill |
| --- | --- |
| ![Farmstead and crops](preview/farmstead.png) | ![Mill wheel](preview/watermill.png) |

### Civic buildings and homes

| Building | Resident | Look for | Entrance |
| --- | --- | --- | --- |
| Courthouse | Magistrate | Stone entrance, bench and public seating | `/tp @s -6864 73 100 90 8` |
| Bounty office | Bounty clerk | Wanted notices and a map desk | `/tp @s -6906 71 76 -90 8` |
| Treasury | Treasurer | Barred windows and a records desk | `/tp @s -6864 76 131 90 8` |
| Barracks | Watch captain | Rows of red beds and footlockers | `/tp @s -6810 65 64 180 8` |
| Cemetery | - | Gated burial ground, markers and flowers | `/tp @s -6853 74 115 90 8` |
| Library | Librarian | Reading room with shelves on both sides | `/tp @s -6853 74 122 -90 8` |
| Townhouse | Householder | Stairs and an upstairs balcony | `/tp @s -6915 70 70 180 8` |
| Merchant mansion | Merchant | Wide entrance, pillars, hall and balcony | `/tp @s -6838 65 19 -90 8` |
| Small farmstead | Smallholder | Wheat and carrots on either side of the path | `/tp @s -6849 65 23 90 8` |
| Empty homestead | - | Marked boundary and open grass lot | `/tp @s -6849 65 31 -90 8` |

![Open homestead opposite the merchant mansion](preview/plot.png)

## Playtest checklist

- Follow the [evening tour](#evenings-in-town). Watch the tavern tables and a street bench. Check for one person per seat and a clear route back to bed.
- With Macaw's installed, sit down before the evening rush. Check that a resident leaves your place free.
- Right-click a spruce street chair and an oak garden chair. Stand up and check that you can reach the path on foot.
- In the eastern market town, follow the florist to the stall, then try `/time set 10500` and watch the innkeeper walk to the well. Check that both can walk past the chairs.
- Compare the townhouses along the west wall. Look at the roof corners, dormers, shutters and chimney joins from ground level and above.
- Visit the bookshop, tailor, general store and apothecary. Check that the stock and lighting suit each shop and that the displays leave a clear entrance.
- Walk from a gate to the square. Check for abrupt steps, flooded paths or overhanging trees.
- Follow a resident between their station, front door and bed. Leave the city and return to check for missing or duplicate residents.
- Try both landings and the balcony doors in a townhouse and a merchant mansion.
- Check whether you can recognize the trades before reading the signs. Compare the lighting, stairs and roof joins with and without Macaw’s mods.
- Record the coordinates, seed and mod list for anything that looks misplaced.

The buildings, furnishings and resident routines are prototypes. Wheels are stationary. Fishing huts and watermills favor wet sites and have built-in channels, so they may sit inland. The notice board now offers [jobs, deliveries and stalls](commerce.md). Guards can [arrest wanted players](law.md). Players can [lease or buy a product line](business.md) at eleven kinds of shop. Vanilla structures remain disabled across all dimensions, including strongholds. Keep ordinary survival saves on the regular alpha.

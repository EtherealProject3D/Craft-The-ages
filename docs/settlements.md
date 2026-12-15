# Craft the Ages · Settlements and city tour

**0.3.0-preview.9 · Fabric · Minecraft Java 26.3**

![City gate beside the water](preview/gate.png)

Preview 9 keeps the five settlement sizes, 36 resident roles and all 28 additions from Previews 6 through 8. New settlements use different roofs, materials and shopfronts. Settlements already saved in older worlds keep their original appearance.

## Find all five sizes

Restart Minecraft. Use a **new default world**, seed **`777777`**, with commands allowed and **Generate Structures** on. Run `/gamemode spectator` and `/time set noon`. Let the terrain load before moving. Change to Creative on a clear street before opening doors or talking to residents.

| Settlement | Plot range | Tour stop on this seed | Overhead view |
| --- | --- | --- | --- |
| Hamlet | 6 | Six original households | `/tp @s 1385 112 -1446 155 44` |
| Village | 8–12 | Smaller trades and gardens | `/tp @s 1369 107 1114 155 44` |
| Market town | 15–21 | Eastern town with the [Preview 5 buildings](town-preview.md#preview-5-building-tour) | `/tp @s 1736 100 195 -40 34` |
| Borough | 26–32 | Larger group of workshops and homes | `/tp @s 4793 107 74 155 44` |
| Walled city | 41–44 | Full prototype set, 44 plots, 41 residents and four gates | `/tp @s -6839 109 106 155 44` |

The board by the well shows the size and occupied or reserved plot count. A shared wheat garden, the board and fortifications are outside that count. The original six workers meet at the well after work. Other residents take their breaks near their own doors. Try `/time set 10500` for a break, `/time set midnight` for sleep and `/time set noon` for the next shift.

Centers start at least 1,600 blocks from the generator’s spawn origin. Nearer sites can be hamlets, villages or market towns. Boroughs can start at 3,400 blocks and walled cities at 5,000. The seed selects a size within those limits. Ground that cannot support enough connected plots for that size is skipped. Existing saved settlements keep their layouts.

![A six-household hamlet among the birches](preview/hamlet.png)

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
| ![Stepped gable and book display](preview/bookshop.png) | ![Townhouse study](preview/loft.png) |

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

- Compare the townhouses along the west wall. Look at the roof corners, dormers, shutters and chimney joins from ground level and above.
- Visit the bookshop, tailor, general store and apothecary. Check that the stock and lighting suit each shop and that the displays leave a clear entrance.
- Walk from a gate to the square. Check for abrupt steps, flooded paths or overhanging trees.
- Follow a resident between their station, front door and bed. Leave the city and return to check for missing or duplicate residents.
- Try both landings and the balcony doors in a townhouse and a merchant mansion.
- Check whether you can recognize the trades before reading the signs. Compare the lighting, stairs and roof joins with and without Macaw’s mods.
- Record the coordinates, seed and mod list for anything that looks misplaced.

The buildings, furnishings and resident routines are prototypes. Wheels are stationary. Fishing huts and watermills favor wet sites and have built-in channels, so they may sit inland. The notice board is illustrative. Buying property, operating shops, production chains, contracts, arrests and rentals are still planned. Vanilla structures remain disabled across all dimensions, including strongholds. Keep ordinary survival saves on the regular alpha.

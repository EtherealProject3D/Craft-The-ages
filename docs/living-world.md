# Beta 3.1 Build 1.25 · Farms, wilderness and freight

**Craft the Ages 0.4.0-beta.3.1-build.1.25 · Minecraft Java 26.3 · Fabric**

Beta 3 combines the [town life](town-life.md) and [business](business.md) previews with three ways to spend a season. Build a farm away from town, prepare for a winter in the woods or earn money on the road. You can grow crops, keep animals and make every food here without visiting a shop.

Restart with the same mod version on the server and clients. A Beta 3 preview world can keep its existing farms, towns and terrain. Look for unexplored chunks if you need new structures or wild trees. For the fixed travel links, use the matching preset and seed in the [terrain guide](terrain.md).

## Claim a home

Find open land at least 40 blocks from world spawn, outside towns and other claims. Stand near the middle of your future farm and type `/ages farm claim`. A claim includes the center block and 16 blocks in each direction, including vertically. Shared access works separately from town leases.

| Command after `/ages farm` | What happens |
| --- | --- |
| No argument | Show boundaries, zone centers, stored produce and remaining harvests. |
| `name Willow Farm` | Choose a name up to 32 characters long. |
| `invite Alex` | Give access through doors and gates. Open countryside remains walkable. |
| `helper Alex` | Allow household use including storage and beds. |
| `share Alex` or `revoke Alex` | Grant building and farm access or remove a saved guest by name. |
| `expand` | Spend 32 oak planks to widen the square from 33 to 49 and then 65 blocks. Keep the area loaded and clear. Height stays the same. |
| `field`, `pasture` or `orchard` | Mark one center per zone at your feet. Repeat to move that zone. |
| `hire` | Pay one gold coin in town for three successful harvests, up to 30 in reserve. |
| `collect` | Stand at home to collect the stored produce. Leave space in your inventory. |
| `release confirm` | Give up the claim after collecting all produce. Unused harvests are lost. |

Farmhands work through the farm ledger. No worker has to walk from town. On a new day, while the field is loaded, one shift picks up to eight ripe new crops in a 9 × 9 square centered on the field marker, within one block of its height. An empty field costs no shift. Each crop has its own storage limit.

## The first harvest

Break short or tall grass for a chance at barley, oats, rye, flax, cabbage, onions, grapes or hops. Sow on tilled soil with light. Turn one harvested crop into two seeds in the crafting grid. A ripe plant drops a seed and two produce if broken. **Right-click with an empty hand** to keep the plant growing. Harvesting this way gives two produce plus one each for compost, a different previous crop and autumn.

- Make two compost from one manure and one wheat seed. Apply once to farmland for three harvests.
- Fill a watering can by clicking a submerged block or a water cauldron. Use it on soil or a crop to wet up to 25 farmland blocks. A canal provides longer-lasting irrigation.
- Mark an orchard within eight blocks of a growing oak or cherry with a developed trunk. Use an apple on the base of the tree. After two days, use an empty hand for three apples. The graft can bear again every two days outside winter.
- Grapes, hops and onions prefer warmth. Hot biomes slow the other crops. Dry summer days can bring drought, which slows unwatered soil.

## Pasture care

Keep cattle, sheep, pigs or chickens within eight blocks of the pasture marker and inside your property. Fence the pasture yourself. The game checks loaded animals once per day. Empty-hand use shows sex, age, food, water, mood and pregnancy. Animals outside a marked pasture use their normal routines.

Grass underfoot feeds an animal outside winter. A feed trough accepts wheat, wheat seeds, barley or oats one at a time. A bucket adds eight servings to a water trough and returns the bucket. Both troughs hold 32 servings. A nearby water block can serve the pasture directly.

Well-fed, watered adults with mood 3 or 4 can breed in opposite-sex pairs outside winter. Pregnancy lasts two days. Automatic births stop at 16 animals in the pasture. A content cow gives one milk bucket daily, hens supply a nesting box and shorn sheep regrow wool. Sneak with an empty hand to collect manure. Use a nesting box to take stored eggs.

## Crafting patterns

Read each row left to right. A dot means an empty slot. Use a crafting table for three-row patterns. P means any planks, L any log, S loose stone, I stick, T copper ingot, B barrel and C campfire.

| Item | Top | Middle | Bottom | Other ingredients |
| --- | --- | --- | --- | --- |
| Hand mill | `.S.` | `SFS` | `PPP` | F flint |
| Butter churn | `.I.` | `PBP` | `PPP` | |
| Cheese press | `IPI` | `L.L` | `PPP` | |
| Drying rack | `III` | `L.L` | `P.P` | |
| Smokehouse | `PPP` | `B.B` | `SCS` | |
| Brewing barrel | `.P.` | `LBL` | `PPP` | |
| Fruit press | `.I.` | `PBP` | `SSS` | |
| Cooking pot | `T.T` | `.T.` | `.C.` | |
| Bread oven | `RRR` | `R.R` | `RCR` | R individual brick |
| Feed trough | `P.P` | `PPP` | `I.I` | |
| Water trough | `P.P` | `SBS` | `I.I` | |
| Nesting box | `P.P` | `PHP` | `PPP` | H wheat |
| Watering can | `.T.` | `TTT` | | |
| Field guide | `AG` | `GD` | | A feather, G paper, D leather |
| Wagon kit | `DND` | `PWP` | `S.S` | D leather, N linen, W chest |

Three flax make one linen. One linen makes three string. Both recipes are shapeless.

## Cooking and preserving

Use the station empty-handed to see its recipes. Hold the first ingredient and right-click to make a batch. The game checks all ingredients and inventory space before taking anything. Both dairy stations return the bucket.

| Station | Inputs | Output |
| --- | --- | --- |
| Hand mill | 2 of one grain, wheat, barley, oats or rye | 2 flour |
| Drying rack | 2 beef, 2 porkchops or 2 raw game | 2 jerky |
| Drying rack | 2 cod or 2 salmon | 2 dried fish |
| Smokehouse | 2 of one meat listed above and 1 charcoal | 2 smoked meat |
| Butter churn or cheese press | 1 milk bucket | 2 butter or 2 cheese |
| Fruit press | 3 apples or 3 grapes | 1 matching juice |
| Brewing barrel | Apple juice, grape juice or 2 barley with 1 hops | Cider, wine or ale respectively |
| Cooking pot | 2 oats or 1 cabbage with 1 onion | Porridge or vegetable stew |
| Bread oven | 3 flour and 1 charcoal | 5 bread |

The miller buys grain, the grocer buys vegetables and grapes, and the weaver buys flax and linen. Try the brewery for hops, the fishery for dried fish and the inn for dairy, smoked meat and drinks. Local stocks and budgets still apply.

Home-brewed ale and cider come in copper tankards. Wine comes in a gold goblet. Hold **Use** to drink, even at full hunger. Home brewing leaves no empty vessel after drinking. For [table service](town-design.md#table-service), finish your drink while seated so staff can collect the borrowed tankard, glass or goblet. Brewing recipes and saved stock carry over.

## Seasons and travel

Use `/ages trail` to check season, day and exposure. Carry a field guide for additional journal pages and nearby wildlife signs. Use the guide to read tracks less than two minutes old within 64 blocks. Direction, distance and the animal’s last movement help you decide where to look.

Winter pauses natural growth of developing custom trees and the eight new outdoor crops. A glass roof admits light and protects crops. Some deciduous crowns change color in autumn and winter. Cold exposure builds outdoors away from town in winter or a cold biome. Water and rain accelerate it. At maximum chill you slow down. A roof, a lit campfire near you, a wool blanket in your pack or a leather tunic on your chest helps you recover.

Edit `config/crafttheages.properties` on the world host and restart. Existing files may need these keys added.

| Setting | Default | Effect |
| --- | --- | --- |
| `seasonDays` | `12` | Days per season, up to 120. Set to 0 to disable seasons. |
| `exposure` | `true` | Set to false to disable the cold penalty. |
| `spoilDays` | `0` | Disabled by default. Set 1–120 for carried cheese, butter, juices, porridge and vegetable stew to turn into compost. |

Spoilage tracks each food type in your pack. Fresh additions share the old batch’s age. Removing every stack of a type until the next check resets that timer. Containers have no spoilage timer. Changing time advances the calendar, contracts and other daily systems together. Use a disposable world for time skips.

## Wagons and escorts

1. Use a wagon kit on your own tamed adult horse. Leave three blocks clear behind it. A covered wagon follows the horse while the route stays clear. Avoid tight gates, cliffs and sharp turns.
2. Use standard market goods on the wagon. It holds up to nine types, one normal stack each. Coins, equipment and modified items are excluded. Use an empty hand to inspect cargo. Sneak empty-handed to unload everything, then again to recover the kit once the order is clear. If separated from the horse, return to the wagon to unload and pack it.
3. Visit two market boards to establish trading records. At the origin stand within ten blocks of your wagon and type `/ages freight`. Choose a destination. Bring eight of the local export, which can be wheat, coal, cod or oak logs.
4. Travel to that town with the wagon. Use `/ages freight deliver` for the base value of eight goods plus 8–80 nickel based on distance. A full warehouse can refuse delivery. Each player can deliver once per destination per day. Use `/ages freight cancel` near your wagon to drop an order and keep the cargo.
5. On the road, use `/ages freight escort` near a traveling merchant. Keep within 14 blocks while the merchant walks at least three blocks per stage. After six stages ask again for 12 nickel. Escort assignments last for that trader’s visit. Regular trade between unloaded towns still runs through their ledgers.

## Two-player checks

Open **F7 → Living world** on ReTerraForged or **F7 → Terrain → Living world** on ordinary terrain. Keep both players on the same build.

- Have a visitor try opening a chest, harvesting, placing blocks and attacking a pasture animal. Grant access and revoke it while the visitor stays on the property. A farm guest has no right to change the claim or collect its stored harvest.
- Try loading the other player's wagon and claiming the same escort. Have one player reconnect mid-journey. Check cargo and payment at the destination.
- Ride a loaded wagon through town gates and along sloped roads. Check the hitch after crossing chunk boundaries. Compare the crop sprites and autumn crowns with your preferred resource pack.

## Automated checks

The town build runs the terrain, town planning, tree form and landing checks. Use JDK 25 and the Gradle wrapper. The following PowerShell example runs the new client suites separately in temporary worlds.

```powershell
try {
    foreach ($route in 'living','field','layout') {
        $env:CTA_TOWN_TEST = $route
        .\gradlew.bat -PtownPreview -PgameTest runClient
        if ($LASTEXITCODE) { throw "Failed $route" }
    }
} finally {
    Remove-Item Env:CTA_TOWN_TEST -ErrorAction SilentlyContinue
}
```

The `living` suite saves and reloads a farm with a herd and wagon. It moves that wagon between loaded markets to check settlement of a freight order. The `field` suite exercises actual wagon following over a short distance, pasture protection, escort checkpoints, drops, watering and spoilage. The `layout` suite checks all twelve test buttons against the footer and opens the last one. A simulated guest exercises server permissions. A journey with two connected clients and long-term economic balance still need human playtesting.

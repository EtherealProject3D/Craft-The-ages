# Beta 2 Preview 3 · Living trees

**Craft the Ages 0.4.0-beta.2-preview.3 · Minecraft Java 26.3 · Fabric**

## Walk the woodland

Restart Minecraft. Try a fresh world with structures on and seed `777777`. On the **Medieval Realms** preset, enable commands, enter `/gamemode spectator` and choose **F7 → Travel → Woodland**. The same stop is `/tp @s -850 65 -242 -84 -15`. Face the birches, then walk toward Highgate to inspect branches near the eaves. On **Default** use **Travel → Foxhill**. See the [terrain guide](terrain.md) for the other stops.

![Birch trees near Highgate in Faithful 64×](preview/woodland.png)

Ordinary terrain works without ReTerraForged. Try the birch forest around X 0, Z 0 on the same seed. Open **F7 → Terrain → Woodland** for the eight checks on ordinary terrain, or **F7 → Woodland** on a local ReTerraForged world. Use **Show passed** if you want to repeat an earlier test.

Wild trees appear at different ages in fresh chunks. A previously generated tree keeps its old shape. You can plant a new sapling in an old clearing. Back up valuable worlds before updating and keep matching Preview 3 builds on all clients and the server. Downgrading a save that contains new blocks can lose those blocks.

## Grow a tree

1. Plant a single sapling on soil in daylight. For an orchard, allow at least ten blocks between trees and 22 blocks of open height for the tallest redwoods. Each sapling grows independently, including dark oak.
2. Watch for a slender, three-block trunk. The medium stage gains branches. A mature tree has a thicker, tapered trunk and a full crown. Press **J** after discovering loose stone for woodland notes.
3. Speed things up with bone meal on the sapling and then the **lowest trunk block**. Natural growth uses random ticks while the area is loaded. Nearby water at soil level and rain can help. Warm, dry conditions slow conifers, and cold slows broadleaf trees.
4. If growth stalls, check daylight above the crown, nearby trees, roofs and paths. Keep the trunk and branches intact. A partially cut tree stops growing. Keep the entire crown inside your homestead when planting on a town plot.

## Identify and harvest

| Tree | What to look for | Harvested log |
| --- | --- | --- |
| Birch | Narrow, pale trunk and upright green crown | Birch |
| Oak | Broad crown with spreading limbs | Oak |
| Dark oak | Stout trunk and extra-wide shade | Dark oak |
| Spruce | Low tiers of needles | Spruce |
| Pine | Longer bare trunk below the needles | Spruce |
| Redwood | Tallest conifer with a thick base | Spruce |
| Willow | Drooping fronds, often near water | Oak |
| Poplar | Narrow column of yellow, orange or red foliage | Poplar |
| Cherry | Low pink canopy | Cherry |
| Acacia | Wide, flat top | Acacia |
| Jungle | Tall trunk and high branches | Jungle |

Pine, redwood and willow saplings can drop from their foliage. Look under **Natural Blocks** in Creative or use these commands with cheats enabled.

```mcfunction
/give @s crafttheages:pine_sapling
/give @s crafttheages:redwood_sapling
/give @s crafttheages:willow_sapling
```

Break leaves by hand for a chance at a stick. Stone and copper axes handle birch, poplar, spruce, pine and redwood. Use bronze or better on the harder woods. A harvested branch yields a stick. Trunk blocks give regular logs for recipes and square construction. Trees still come apart one block at a time. The flint hatchet, limb regrowth, felling and fallen timber are later work.

## Compare textures

The tree models use the active pack’s standard log, end grain, sapling and leaf textures. Swap packs in the same clearing. Packs that replace whole block models or use custom shaders can give different results. The two screenshots below show the same test planting with different render distances.

| Vanilla | Faithful 64× Release 15 |
| --- | --- |
| ![Vanilla birch](preview/birch-vanilla.png) | ![Faithful birch](preview/birch-faithful.png) |

Special trees such as mangroves and azaleas and unrecognized mod templates keep their own generation. The town survey reserves space over roads and buildings. Report stray foliage with the seed, preset, coordinates and a screenshot, especially where chunks from different releases meet.

## Preview 3 test results

On seed `777777` the packaged build passed the clearance scan at 5,191 selected floor and road blocks near Highgate and 4,861 near Foxhill. The scan checks three blocks overhead for new trunks, limbs and crowns. It cannot see a leaf texture extending over a block boundary. Please check the eaves from both inside and outside.

All eleven species reached maturity in the test orchard and survived a save and reload. A separate medium oak continued growing after reload. The planner also checked 100 seeds per species at each of three stages. These checks accelerate growth. Natural pacing over several days and play on a live multiplayer server still need feedback.

## Repeat the automated checks

With Java 25, run `./gradlew -PtownPreview build` for the release and planner checks, then `./gradlew -PtownPreview -PgameTest runServer` for the server suite. Use a disposable client directory for each mod combination. The `forest` route uses ordinary terrain without ReTerraForged.

```powershell
$env:CTA_TOWN_TEST = 'forest'
try {
    .\gradlew.bat -PtownPreview -PgameTest runClient
} finally {
    Remove-Item Env:CTA_TOWN_TEST -ErrorAction SilentlyContinue
}
```

The orchard checks growth, blocked roofs, log and branch drops, leaf collision, starter axes and save recovery. The [terrain routes](terrain.md#reproduce-the-checks) survey natural trees and check the space above town floors and roads. The Medieval Realms route also runs the orchard and the Woodland travel link. For release builds omit `-PgameTest` to keep the test harness out of the installed JAR.

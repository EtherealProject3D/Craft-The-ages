# Beta 2 Preview 1 · ReTerraForged field guide

**Craft the Ages 0.4.0-beta.2-preview.1 · Java Edition 26.3 · Fabric**

## Start the tour

Restart the game, then create a new world. On the Game tab leave **ReTerraForged** enabled with its **Default** preset. Use seed `777777`, enable structures and allow commands. Confirm the experimental world prompt. Keep this separate from existing saves.

Use `/ages terrain` to confirm that the preset is active. The command reports sea level, build limits and the name, size and market height of the town you are standing in. With permission you can click a search for a town, a wayside or a camp.

For the first-day survival test, gather resources at spawn before using the tour. For sightseeing, run `/gamemode spectator` and `/time set noon`. Open **F7 → Travel**. The local terrain tour checks for an active ReTerraForged preset and seed `777777`. Its fixed positions are for the unmodified Default preset. On a custom preset, another seed or a remote server choose **Locate** and follow the coordinates in chat. Descend to solid ground before returning to Survival.

| Stop | Spectator command | Look for |
| --- | --- | --- |
| Foxhill | `/tp @s -1224 130 -1156 0 55` | Forest market, side streets and well at Y 88 |
| Highbrook | `/tp @s 6264 175 72 0 80` | Walled city, eastern riverbank, plots and well at Y 74 |
| Wayside | `/tp @s 344 150 40 0 80` | Shelter and its approach |
| Outlaw camp | `/tp @s -760 150 184 0 80` | Camp clearing and bedrolls |

![Highbrook beside the river on the terrain tour](preview/highbrook.png)

## What to check

- **Terrain tour** has four stops. Inspect paths, foundations, water and foliage. The planner samples the central square for sharp drops and surface water. It can try progressively smaller layouts at the same center. The shelter and outlaw camp also check for water and overhead space.
- **Landscape** has three checks. Approach from beyond normal view distance, follow the edge of the forest and revisit a saved world. Record gaps, floating roofs and abrupt changes in distant terrain. Let the distance renderer finish loading before comparing. Performance depends on graphics options, processor load and the amount of new terrain.
- **First day** has two checks. Record access to gravel, softwood, clay, sand, copper, tin and nickel. The starting tools and trees still use the earlier progression. The new forestry models and branch-only hatchet are later work.

F7 opens the terrain checklist in a local ReTerraForged world. For remote play enter **F7 → Terrain** from the town player view. Marks and notes stay in a separate session 4 record. Use **Save report** to export locally. **Towns** opens the earlier 58 checks. Those links use [ordinary terrain](beta-1.md), so turn off ReTerraForged during creation of a separate world for that tour.

## Tested combinations

Use Java 25, Fabric Loader 0.20.1 and Fabric API 0.165.2 or newer for 26.3. Match gameplay mods and use the saved world preset when hosting. Installing a world generator does not convert an existing save. Keep its dependencies when reopening a world.

- [ReTerraForged: From the Ashes 0.0.39 for Fabric 26.3](https://github.com/Vladeezyy/reterraforged/releases/tag/v0.0.39-26.3) supplies terrain and its current trees. The mod still loads on ordinary terrain without it. For a dedicated server follow the project's instructions for the matching preset datapack.
- [Distant Horizons 3.3.4](https://modrinth.com/mod/distanthorizons/version/TGgEbP9A) is the recommended optional renderer for the tested Iris 1.11.7 and Sodium 0.9.2 combination. Leave SeedGen out. Give distant generation time after teleporting.
- [Voxy 0.2.20 beta](https://modrinth.com/mod/voxy/version/iIrM8ZKQ) is a separate alternative. Test one distance renderer at a time. No renderer is required for settlement placement.

The screenshots show the normal Overworld with Faithful 64× Release 15. The terrain test also ran with vanilla textures. GeoForge planet crossings, shader packs, remote multiplayer visuals and long-distance frame rates still need separate evaluation. Vanilla structure suppression remains active in every dimension.

## Reproduce the checks

Use JDK 25 and `./gradlew -PtownPreview build` for packaging and the terrain survey regression suite. For an isolated client test, place the matching ReTerraForged JAR and optionally one renderer with its dependencies in `build/clienttest/mods`. Keep the release JAR out of that folder when using the source harness.

```powershell
$env:CTA_TOWN_TEST = 'terrain'
try {
    .\gradlew.bat -PtownPreview -PgameTest runClient
} finally {
    Remove-Item Env:CTA_TOWN_TEST -ErrorAction SilentlyContinue
}
```

The test creates a fresh preset world, checks active terrain, verifies structure filtering and tour coordinates, samples both ores, follows an F7 link, visits both markets and reopens the save. The [ordinary terrain checks](commerce.md) use a separate test instance without ReTerraForged.

Release JAR SHA-256 `6e138d7e58c278eb70ff5a1575b20357cefca8a84d78644ec27fb6328fc1b3f2`.

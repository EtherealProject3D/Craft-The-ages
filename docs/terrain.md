# Beta 2 · ReTerraForged field guide

**Craft the Ages 0.4.0-beta.3.1-build.1.20 · Java Edition 26.3 · Fabric**

## Choose a world

Restart Minecraft and **create a fresh world** to see the full update. Leave structures on, allow commands for travel and use seed `777777`. The mod adds **Medieval Realms** to the ReTerraForged preset list on client startup. On the **Game** tab set **World Generation** to **ReTerraForged**, click **ReTerraForged Settings**, and scroll to the top of the left column. Select **Medieval Realms** above Default and click **Done**. Check the preset name below the settings button. The mod leaves Default and any existing `config/reterraforged/presets/Medieval Realms.json` alone. ReTerraForged remains optional for ordinary worlds.

Medieval Realms favors wider plains and dales, gentler hills, taller mountain ranges, broader riverbanks and larger lakes. Terrain still depends on the seed. Open **F7 → Travel** after entering `/gamemode spectator`. On other presets, seeds and remote servers use **Locate** and follow the coordinates in chat. Use `/ages terrain` to check sea level and the settlement under you. Descend to safe ground before switching to Survival.

| Preset | Spectator command | What to inspect |
| --- | --- | --- |
| Medieval Realms | `/tp @s -792 130 -248 0 80` | Highgate market, well at Y 66 |
| Medieval Realms | `/tp @s -850 65 -242 -84 -15` | Woodland beside Highgate, birches and roof clearance |
| Medieval Realms | `/tp @s 520 150 72 0 80` | Outlaw camp |
| Both | `/tp @s 344 150 40 0 80` | Wayside entrance and threshold |
| Default | `/tp @s -1224 130 -1156 0 55` | Foxhill market, well at Y 88 |
| Default | `/tp @s 6376 175 -216 0 80` | Oakhill borough, well at Y 67 |
| Default | `/tp @s -756 91 202 180 65` | Road crossing near the outlaw camp |

In Default, the Foxhill homestead at `-1262 86 -1123` has a parchment deed sign. The Oakhill stop replaces the old eastern stop on newly generated terrain.

## Field checks

F7 has 28 terrain checks, including eight in **Woodland** and eight in **Woodcutting**. New local worlds hide prior passes and flag previous failures for retesting. Use **Show passed** to revisit a stop. Notes and actual marks stay in each world's report. A prior pass applies to the checklist item across presets. Use **Save report** to export locally. Check **Woodland → Forest edges** for leaves and branches inside buildings. See the [forestry guide](forestry.md) for the growth and texture tests.

1. **Start in Survival.** Break leaves by hand. With a stick in your main hand, break gravel for 1–3 loose stones. A bare hand can still yield gravel. Look for tin from Y 20 to 136. Nickel retains nine attempts from Y −48 to 64 and gains five from Y 32 to 96 per new chunk. Some attempts miss suitable rock. Use an iron pickaxe.
2. **Walk the town with auto-jump off.** Check slopes in both directions, intersections, forge yards, barn entrances, gates and raised doorways. Main roads can widen to five blocks, with narrower lanes and cobblestone retaining walls. Record coordinates for any jump, exposed foundation or blocked path.
3. **Visit a square.** The gallows or execution block opposite the notice board is scenery. Current sentencing is unchanged. New cities have open approaches and outlying neighborhoods. Their surveys still require a dry plateau and gentle slopes near the gatehouses. Unsuitable sites try smaller settlements.
4. **Test property rights.** Try one public dig, buy a plot and check owner, guest and revoked access. Repeating a witnessed violation within 15 seconds can trigger a charge. Tunnel in from outside at least ten blocks below the original ground and street surface. Test at depths nine and ten. See [the deed guide](commerce.md).
5. **Follow the country road.** Short, clear gaps between fresh road sections can receive timber decks. Merchants check for a reachable destination and can turn back. Longer crossings and obstructed terrain still need observation.
6. **Save and return.** Leave a marker on your own land or outside town. Reopen the world and confirm the marker, town, local record and F7 state.

![Timber crossing near the Default outlaw camp](preview/ravine.png)

## Compatibility

Use Java 25, Fabric Loader 0.20.1 and Fabric API 0.165.2 or newer for 26.3. Match gameplay mods and use the saved world preset when hosting. Installing a world generator does not convert an existing save. Keep its dependencies when reopening a world.

- [ReTerraForged: From the Ashes 0.0.39 for Fabric 26.3](https://github.com/Vladeezyy/reterraforged/releases/tag/v0.0.39-26.3) supplies terrain and tree locations. Craft the Ages grows supported species there. The mod still loads on ordinary terrain without it. For a dedicated server follow the project's instructions for the matching preset datapack.
- [Distant Horizons 3.3.4](https://modrinth.com/mod/distanthorizons/version/TGgEbP9A) is the recommended optional renderer for the tested Iris 1.11.7 and Sodium 0.9.2 combination. Leave SeedGen out. Give distant generation time after teleporting.
- [Voxy 0.2.20 beta](https://modrinth.com/mod/voxy/version/iIrM8ZKQ) is a separate alternative. Test one distance renderer at a time. No renderer is required for settlement placement.

These screenshots use Faithful 64× Release 15. Solas V3.9 GeoForge preview 1 declares `gbufferProjectionInverse` in both the shared uniforms and the Distant Horizons terrain and water programs. Leave that shader off for these checks. The shader archive is unchanged. GeoForge planet crossings, shader packs, remote multiplayer visuals and long-distance frame rates still need separate evaluation. Vanilla structure suppression remains active in every dimension.

## Beta 2 test coverage

The release was exercised on seed `777777` using Default and Medieval Realms with Distant Horizons, including the Town justice and Woodcutting checklists, the Woodland link and both F7 town links, ore generation, the square platform, the nine- and ten-block boundary and reopening the world. On Default a simulated buyer claimed a plot, granted access and revoked it. The checks also found both halves of the wayside door and 12 deck blocks over the reported ravine. Server gameplay tests and the settlement planner suite run separately.

Walk streets with auto-jump disabled and watch actual residents during shift changes. A planner check cannot detect every decorative obstruction. Live multiplayer, distant performance and arbitrary custom presets still need player testing.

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

Set `CTA_TOWN_TEST` to `realms` for Medieval Realms. The Default test creates a fresh preset world, checks active terrain, verifies structure filtering and tour coordinates, samples both ores, follows an F7 link, visits both markets and reopens the save. The [ordinary terrain checks](commerce.md) use a separate test instance without ReTerraForged.

Release JAR SHA-256 `e6ac931e7906d7c8a1151e885d1b6a4868e15875feb71a39ff5b993fcfe32234`.

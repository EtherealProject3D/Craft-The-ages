# Craft the Ages • Town design

**Beta 3.1 Build 1** · `0.4.0-beta.3.1-build.1` · Minecraft Java 26.3 · Fabric

## Take a walk through Elderford

Create a **new Creative world** with commands enabled. Choose **Superflat** with the standard grass layers. Any seed works. The tour uses the same survey on every flat plane so two people can compare the same corner of the same street.

1. Press **F7** and choose **High street**. The first visit builds the city. Take a moment to let distant chunks appear. Look up at the heraldry, then follow the lane around the bakery to the rear doors.
2. Choose **Courtyard**. Check the back stairs, the planted lane, the handcart and the open path between the trees and the doors.
3. Visit **Inn** and **Bakery** in daylight. Compare the reception desk and guest hall with the baker's display cases, brick oven and scales.
4. Choose **Evening**, then **Tavern**. Look for the raised stage, hearth, games tables, publican and minstrel. Give residents a little time to arrive.
5. Visit **Gateway** and **Homesteads**. Follow the green lane along the wall. **Aerial** starts you in flight so you can compare roofs and courtyards.
6. Open **Design checks** to mark the twelve review items. **Save report** exports your notes under `crafttheages-playtests`. The tour has its own checklist per world.

![Elderford’s joined market street with timber fronts, flower boxes, shop signs and suspended lanterns](preview/b31-street.png)

The first visit permanently builds each exhibit in its own bay. The tour checks for a flat, unchanged surface and refuses an obstructed bay. Use a disposable Superflat world for construction tests. Existing exhibits are left in place on repeat visits. Time buttons change the world clock, affecting contracts, harvests and sentences for everyone. The tour requires Creative or Spectator and permission to teleport. Survival players can walk through a built exhibit.

| F7 destination | Command | Center X, Z | Taverns | Inns |
| --- | --- | --- | --- | --- |
| Block hall | `/ages design blocks` | 384, 0 | — | — |
| Hamlet | `/ages design hamlet` | 576, 0 | 1 | 1 |
| Village | `/ages design village` | 768, 0 | 1 | 1 |
| Market | `/ages design market` | 960, 0 | 2 | 1 |
| Borough | `/ages design borough` | 1152, 0 | 2 | 2 |
| City | `/ages design city` | 1344, 0 | 3 | 2 |

Use `/ages design` for clickable chat links. City destinations also accept `street`, `court`, `gate`, `view`, `homes`, `forge`, `inn`, `bakery`, `tavern`, `games` and `square` after `/ages design`. Remote players can open **F7 → Town design**. The design menu opens automatically in a local Superflat world.

## Buildings and materials

In the block hall, six aisles of twelve labeled pieces cover framing, awnings and signs, taverns, lodging, retail displays and streets. Search the **CTA** tabs in Creative for those 72 pieces, six additional variants and the mod's existing tools and materials. The 15 tabs separate related groups. Place a directional piece while facing its support. Wall fittings and lamps need space above or in front of their backing. These props are for Creative building and town generation. The display bed, casks, shelves and hearth are decorative. Inns use functional beds in the guest rooms.

![The inn with a blue and gold runner leading to its fireplace](preview/b31-inn.png)

The models reference the active pack's wood, stone and cloth materials. Original motifs and small props use dedicated art. Macaw's compatible blocks are selected when available, with vanilla alternatives for seats and roofing. Screenshots here show an actual Fabric run with standard textures.

The same planner runs on new terrain. It reserves attached rows as a group, including the court and side passages. On steep land it can use detached shops, omit a venue or choose a smaller settlement. Walls need a gentle site. Saved settlement surveys retain their original layout. For terrain tests, make a separate ordinary or [Medieval Realms](terrain.md) world and use `/locate structure crafttheages:market_town`. The coordinates above apply only to the flat tour.

## Opening hours and homes

| Premises | Local hours |
| --- | --- |
| Inn reception | 24 hours with rotating staff |
| Inn meals | 06:00–22:00 |
| Tavern | 16:00–02:00 |
| Baker, mill, farm and fishery | 06:00–16:00 |
| Market, florist, grocer and weaver | 07:00–18:00 |
| Butcher and herder | 07:00–17:00 |
| Forge, tannery, carpenter and brewery | 08:00–17:00 |
| Stable | 06:00–21:00 |
| General store, treasury and most other counters | 09:00–17:00 |

![The baker at the counter beside the scales and pastry case](preview/b31-bakery.png)

Read the posted hours or check the town map. In Survival, staff can ask you to leave at closing. A business manager can access the shop after hours. Private homes require a personal friendship with a resident of that household and a clean local record. Large shops have an outside stair or rear entrance. Some other workers commute from townhouses or use a separate staff room. The two inns in a city share the town's inn business and have distinct guest rooms. Supper times and visits vary by household and day.

Owners can remove a purchased plot's sign and supports. The deed is stored in the town ledger. The sign itself is no longer needed. Use `/ages invite Name` for entry, `/ages helper Name` for household use and `/ages trust Name` for building. Review with `/ages access` or remove a grant with `/ages revoke Name`. Wilderness farms use `/ages farm invite`, `helper`, `share` and `revoke` with the player's name. Grants are permissions. Ownership remains with the deed holder.

## Tavern games

![A musician on stage across from the publican’s counter and game tables](preview/b31-tavern.png)

Right-click a game table, then open chat with **T**. You can also use `/ages games` beside the table. Pick Liar's Dice, Hazard, Thirty-One, Checkers, Nine Men's Morris or Chess. Follow the clickable moves. In Hazard the first player casts against the banker. Use **More moves** for long lists and **Refresh** to redraw a position.

* Practice free or stake **1, 2 or 5 nickel** per side. A publican or minstrel can play for the house. Each table has a limited house purse that starts at 24 nickel.
* Invite a nearby player for 30 seconds. Both players must be at the table when the invitation is accepted. Both pay the displayed stake then. A winner takes the pot. A draw returns both stakes.
* Stay near the table. Resignation, departure or two minutes without a move forfeits the game. Closing time cancels play and refunds the stakes. A saved unfinished match becomes a refund after restart. If your inventory is full, make space and type `/ages games` to collect.

## Optional local music

The client reads a playlist from an enabled resource pack. A server sends only a volume level. Each player supplies their own local audio and can use the **F7 → Town design** slider and Minecraft's jukebox volume control. The sound fades outside the tavern and stops at closing. Without the pack, the musical performance is silent.

To prepare your own local pack, use a recording you have permission to use and install FFmpeg. Run this command in PowerShell from the repository, with your recording's path.

```powershell
.\tools\New-TavernPack.ps1 -Recording 'D:\Music\tavern.flac'
```

Copy the resulting `build/Craft the Ages Tavern` folder into your instance's `resourcepacks` directory. Enable it in Resource Packs and rejoin the world. The converter keeps your source intact and needs a fresh output directory. It writes streamed Ogg Vorbis segments, a sound event index, a playlist and pack metadata. No recording is distributed with the project.

## Two-player review

Have both players connect with the same mod version. Claim a plot, remove its post, and grant the second player entry, then household use, then build access. Test each tier in Survival, downgrade and revoke it, and check the boundary on both sides. At a tavern, play a free game and a one-nickel game. Compare both balances and check the result after reconnecting. Keep a separate copy of any important world before testing a beta.

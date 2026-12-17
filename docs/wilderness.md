# Beyond the town gates

**Craft the Ages · 0.4.0-beta.2-preview.2 · Minecraft Java 26.3 · Fabric**

**Preview 2 world generation.** The fixed ordinary-terrain stops in this guide refer to earlier layouts. Existing settlements retain their surveys. For a new world use the [Preview 2 field guide](terrain.md) and F7 → Travel → Locate. New town sizes, plots and addresses can differ.

**World selection** — The fixed coordinates here use ordinary terrain with ReTerraForged switched off. For Foxhill and Highbrook use the [ReTerraForged tour](terrain.md).

Restart Minecraft after updating. Wildlife can move into existing terrain. Outlaw camps generate only in fresh terrain with structures enabled. You can live in the wilderness without ever visiting a town or a camp.

![A staged comparison of the bear, boar and deer in Minecraft](preview/wildlife.png)

## Where to find wildlife

Watch an animal within 24 blocks for a few seconds. Press **J** to read the new field notes. The journal remembers each species across deaths.

| Animal | Where to look | What to expect | Bench yields |
| --- | --- | --- | --- |
| Deer | Plains, meadows, forests and taiga | Travel in small herds. Crouching reduces their alert distance from 12 blocks to four. | Raw game and wild hide |
| Wild boar | Woods and grasslands | Move in groups, avoid bears and defend themselves when provoked. | Pork and pig hide |
| Brown bear | Forest and taiga | Solitary. Hunt nearby wild deer or boar, then take a long break. Usually leave players alone. | Raw game and wild hide |

During daylight, the server checks for room around each non-spectator player every 20 seconds. The game looks for suitable ground 36–65 blocks away. The local limit is eight animals within 96 blocks horizontally and 40 vertically of the proposed herd. Each successful starting chunk rests for 24,000 server ticks. A nearby chunk can repopulate sooner. There is no breeding system yet.

## Make a meal or a shelter

At a crafting table, put a knife and a carcass at opposite ends of one row. Leave the middle empty. A regular carcass yields two of each item in the table above. A damaged one yields one of each.

Cook raw game on a lit campfire, in a furnace or in a smoker. A roast restores four hunger icons. The butcher buys raw game and the tanner buys wild hides during working hours. The [market guide](commerce.md) explains daily budgets and pricing.

To make a hide tent, use five wild hides and four sticks. The original cow-hide version still works. Use one kind of hide throughout.

| | | |
| --- | --- | --- |
| Hide | Stick | Hide |
| Hide | Stick | Hide |
| Stick | Hide | Stick |

## The forest camp

![A canvas shelter and its two guards](preview/outlaws.png)

On a fresh Normal world with seed `777777`, commands and structures enabled, try these commands in order. Wait for the ground to load before returning to Survival.

```mcfunction
/gamemode spectator
/time set noon
/tp @s -1399.5 66 957.25 180 8
```

On another seed, use `/locate structure crafttheages:outlaw_camp`. Look near the middle of the reported chunk for a canvas shelter and smoke. Camps avoid the first 640 blocks around the world generation origin and keep away from towns.

In Survival, the outlaws warn you within 12 blocks. After four seconds the highwayman will pursue a visitor within nine blocks of the center and the bandit within six. Leave the 16-block area to end pursuit. Right-click one empty-handed to detain them. Take the record in **J** to a guard or to **Law & bounties** on the town board. [Reporting the capture](law.md) earns 12 nickel. The watch pays one bounty per hunter per town per day. No contract is needed to find an outlaw.

Camp occupants are placed once. A cleared camp stays empty. Peaceful difficulty, disabled mob or monster spawning, or setting `overworldMonsterPercent` to zero leaves camps unguarded. The preview also filters three out of four otherwise eligible natural vanilla monster placement checks under open Overworld sky. The existing Overworld setting still applies. The extra filter leaves caves and other dimensions alone.

## New in Beta 1

Use `/ages map` for the shared gazetteer and `/locate structure crafttheages:wayside` for new shelters, farm remnants and ruins. With seed `777777` a test site is near X 72, Z -840. Its type varies with coordinates. Roads can stop at unsuitable ground.

Feed a pair of nearby deer wheat or boars carrots. The herd cap applies to breeding too. Wild deer also react to wolves, and young deer avoid foxes. See [travel and survival](beta-1.md#travel-and-survival) for controls, recipes and limits.

## Check the beta

Use **F7 → Wildlife** and **Outlaw camp** to rate the two encounters. Look under **Automated results** for game processing, forest trade and camp rewards. The full tour remains under **All sections**. To reproduce the automated route with JDK 25, run the following in PowerShell.

```powershell
$env:CTA_TOWN_TEST = 'wild'
.\gradlew.bat -PtownPreview -PgameTest runClient
Remove-Item Env:CTA_TOWN_TEST
```

The test creates a disposable world, locates a generated camp, checks the guards and sets up a controlled animal comparison. It exercises the population check directly to simulate local recovery. It then visits Birchwick to check the reward and trades. Long-term population balance and multiplayer encounters still need player feedback.

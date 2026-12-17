# The town watch

**Craft the Ages · 0.4.0-beta.2-preview.2 · Minecraft Java 26.3 · Fabric**

**Preview 2 world generation.** The fixed ordinary-terrain stops in this guide refer to earlier layouts. Existing settlements retain their surveys. For a new world use the [Preview 2 field guide](terrain.md) and F7 → Travel → Locate. New town sizes, plots and addresses can differ.

**World selection** — The fixed coordinates here use ordinary terrain with ReTerraForged switched off. For Foxhill and Highbrook use the [ReTerraForged tour](terrain.md).

At the notice board, choose **Law**. You'll see your local record, the day's fugitive and any open player warrants. Awake guards, watch captains, magistrates and bounty clerks open the same page. Press **J** to check your own warrants and active hunt on the road.

![A hunter tracking Kit Barrow in Birchwick](preview/townWatch.png)

## Captures outside town

In Preview 15, an empty-handed right-click can detain a bandit or highwayman at a [wilderness camp](wilderness.md). You can carry one capture at a time. Open **Law & bounties** and choose **Report** for 12 nickel. Anyone with an active contract must finish or abandon it first. A warrant in the paying town blocks the claim. A camp reward uses the same daily payment as a board bounty. If a payment fails, the capture stays in your journal.

## Try a hunt first

Restart Minecraft after updating. Use a separate test world for destructive checks. Existing Preview 10–17 towns use their saved streets and guardhouses. Older layouts need fresh terrain. Keep your existing furniture mods in place.

On seed `777777` with structures and commands enabled, visit Birchwick in Spectator. Let the town load and check your footing before switching to Survival.

```mcfunction
/gamemode spectator
/time set noon
/tp @s -6859.5 68 73.5 0 12
/gamemode survival
```

1. Right-click a sign by the well, select **Law** and take the named hunt. Close the menu. Search around the square for a resident labeled **Fugitive**. Allow a few seconds for a clear place to appear.
2. Approach with an empty main hand and right-click before dawn. The town pays **8 nickel** immediately. If change won't fit, make room and try again.
3. Check the board again. Each hunter can take one contract at a time and earn one reward per town per day. You can abandon a contract from any board. At dawn unclaimed contracts expire, and each town offers another hunt.
4. In multiplayer, choose a named player warrant instead of the daily fugitive. Capture works in the Overworld, including another town. You need a clear view within 3½ blocks and a clean record in the issuing town. Another arrest, a more serious charge or surrender cancels the outstanding assignment.

## Try the other side of the law

The law applies to Survival and Adventure players in the Overworld. Creative and Spectator are exempt. Switching modes doesn't erase a warrant.

| Charge | What triggers it | Sentence | Player bounty |
| --- | --- | --- | --- |
| Petty theft | Choose **Steal bread** at the baker or inn and confirm. One loaf leaves shared stock. | 1 night | 4 nickel |
| Trespass or property damage | Repeat a witnessed protected-use or edit attempt after a warning | 1 night | 4 nickel |
| Livestock theft | Attach a lead to town livestock or kill one of those animals | 2 nights | 8 nickel |
| Assault | Injure a resident who survives | 3 nights | 12 nickel |
| Murder | Cause a town resident's death | Return to world spawn | 16 nickel |

An awake guard or watch captain within 32 blocks can pursue you near town. You have five seconds before an officer can arrest you. A traveling hunter can appear near you after a minute, even in a town where you're welcome. Hunters need room on nearby ground. You can also surrender at the issuing board or to a local officer.

For a quick jurisdiction check, leave Birchwick while wanted and visit the hamlet with `/tp @s 1364 71 -1479` on the tour seed. Its board should show a clean record. The Birchwick warrant should remain in **J**. A hunter who catches you there returns you to Birchwick.

## Serving a sentence

Each town keeps only your most serious outstanding charge. Serving it clears that town's case. Warrants elsewhere and delivery standing stay separate. Warrants, sentences and accepted hunts are saved with the world or player.

The guardhouse cell holds you until the required number of dawns has passed. Smaller settlements without a usable cell keep you near the market square. You can eat. Building, breaking blocks and interacting with the town are restricted. Leaving custody returns you to the holding area. Release puts you at the issuing market. With the default clock a full day and night takes 30 minutes. A fallback timer limits the sentence if the clock stops.

For testing, run `/time add 24000` once per night and wait a second between commands. This also advances every shop, stall and room rental in the world.

New squares include a permanent gallows or execution block as scenery. Three strikes, recognition after banishment and new sentencing scenes are planned for a later preview. Murder has a non-graphic resolution. The game displays the verdict and moves the player to the starting point recorded when the Overworld first ran with Preview 13 or later. There is no death screen, loss of inventory or change to the player's bed or property. On an upgraded world with a previously moved world spawn, the recorded point is the one available at upgrade.

## Scope of this preview

- Confirmed theft, livestock crimes, assault and murder remain direct reports. Attempts to use a private plot or damage protected property can draw a warning from an awake resident within 14 blocks who can see you. Repeat the same kind of attempt after one second and before 15 seconds to trigger a local case. The edit remains blocked.
- Use `/ages court` in the issuing town to review the charge and any witness, surrender or pay **24 nickel** on an outstanding one-night case. Fines are unavailable once in custody. Regular merchants refuse service while the local warrant stands. There is no jury or appeal process.
- New town livestock carry an origin marker. In an older settlement the watch recognizes cows, sheep and horses in the corresponding public pens. Keep personal animals out of those pens.
- The daily fugitive is specific to the hunter who accepted the job. Traveling hunters and fugitives are temporary actors. The game can replace them after unloading. They currently wear watch captain and tanner clothing.
- In F7, open **All sections**, turn on **Show passed** and choose **Law and bounties** to see the eight checks. Seven are covered by the release tests, including a world restart during custody. On a disposable save, try reconnecting during a sentence and have another player try to claim the same bounty. Save a report with the test results.

## Reproduce the automated checks

Run in PowerShell with JDK 25. The default release excludes test entrypoints. The law test uses a temporary world, the actual notice board and a simulated second server player. Two separate clients are useful for checking real network timing.

```powershell
.\gradlew.bat -PtownPreview build
$env:CTA_TOWN_TEST = 'law'
.\gradlew.bat -PtownPreview -PgameTest runClient
Remove-Item Env:CTA_TOWN_TEST
```

See the [market guide](commerce.md) for the trading tests and the [town tour](settlements.md) for other locations.

# Beta 3.1 Build 1.18 · Town life

**Craft the Ages 0.4.0-beta.3.1-build.1.18 · Minecraft Java 26.3 · Fabric**

## Busy entrances and crowds

Stand outside a tavern while your LAN partner watches from inside. When two NPCs approach the same wooden door, one should step aside until the other clears the frame. Try a carpeted entrance and a door you opened yourself. Pedestrians leave a player-opened door open. A door they open themselves should close once everyone has cleared it. Friends should gather beside the entrance and leave the landing free.

Compare a named resident on both screens, then reconnect. Permanent residents keep their appearance. Visitors and dining staff favor looks that others in the same role are not already wearing. The ten common street roles have 16 looks each and the other 33 roles have four each. All 292 skins come with the mod.

## Daily routines

In newly generated [Beta 3.1 towns](town-design.md), look for posted business hours, staggered breaks, privately entered homes and taverns open from 16:00 to 02:00. Friends can visit private quarters. Local walkers and travelers arrive throughout the day around loaded streets. Crowds thin out at night. These extra visitors have limited schedules and disappear when their visit ends. Larger taverns employ an extra server. The older tour addresses and fixed meal times apply to earlier surveys.

Choose **Talk** in a shop or at the watch. To skip the counter, sneak and interact with an awake resident. After hours, ordinary interaction usually starts a conversation. An active pursuit takes priority. Travelers and outlaws keep their own interactions.

![The conversation screen showing six choices and the baker’s opinion](preview/conversation.png)

| Ask about | What to look for |
| --- | --- |
| Work | The resident’s trade. A trusted friend can tell you which order is still open and how much it pays. Check the board before you travel. Another player can fill the order first. |
| Town news | Recent cargo, public works or open homesteads. |
| The day | Local weather, time of day and work. Compare a farmer and a miller in the rain. |
| Home | A household name, a housemate or someone they have met. |
| Memories | Past business, witnessed offenses and an accepted apology. |
| Apologize | A chance to repair a grudge once the law allows it. |

**Back** returns to an open shop. Close the conversation and press **J** to read **People I know**. The journal keeps snapshots of your eight most recent contacts. Speak to someone again to refresh their page.

## Earning trust

Each resident remembers each player separately. Existing acquaintances carry over from Beta 2. The six dispositions affect greetings and how often some residents choose the tavern. Residents in the same profession can have different personalities.

- The first conversation earns one point per Minecraft day. The first successful purchase, sale or job at that resident’s counter can earn another. Repeated clicks and failed payments earn nothing.
- At **3 points** you are friends. At **5** you are trusted friends. The meter stops at **6**. Friendship offers information. Regular prices and age requirements still apply.
- An awake local within **14 blocks** who sees an offense can remember it. Petty theft can leave a grudge at −2, assault or livestock theft at −4, and murder at −6. A distant resident can still follow guild rules without claiming to have seen the crime.
- Clear the [local case](law.md) first. Wait until at least the day after the incident. Each accepted apology restores two points toward zero, once per day. A new friendship can start the next day. Ordinary chat and trade cannot erase a grudge. Outstanding local warrants and banishment prevent gains.

## Evening in Ravenbury

For a repeatable tour, create a **fresh ordinary terrain** world with structures enabled, seed `777777` and commands enabled. Use Spectator for teleports. Return to Survival on safe ground before talking. ReTerraForged uses different locations. The same behavior works in existing towns, but new manor residents are assigned when towns generate.

1. Run `/gamemode spectator` and `/tp @s 5512 145 456 0 70`. Use `/time set noon` to find residents at work.
2. Run `/time set 10600` and watch neighbors meet near doorways. They favor a familiar face when both are available.
3. Fly to `/tp @s 5563 135 454 0 80`. Run `/time set 11000` and give the brewer and the manor resident time to walk home. In other towns a different nearby shopkeeper may have the loft. Some florists share a townhouse.
4. Watch from inside around `/time set 11800`. Both housemates must arrive and the town needs food. Each meal draws on local stock. Other residents may meet at a bench or the inn. Storms, blocked doors and unloaded chunks can interrupt a visit.
5. At `/time set midnight` look for two separate occupied beds. Return to noon and follow each person to work.

Households represent people sharing a home. This preview does not simulate genealogies, marriage or children.

## Two players

Use matching builds and mods on the server and both clients. Meet the same baker. Have both players talk and only one buy bread. Expect one point for the visitor and two for the buyer. Compare private journal entries, reconnect and check again. In a disposable world, have one player steal while the baker watches. Resolve the charge and compare **Memories** before and after an apology the next day.

Open **F7 → Town life** on ReTerraForged or **F7 → Terrain → Town life** on ordinary terrain. The eight checks leave room for your own findings. The automated test uses a second server-side player without a second network connection. Live multiplayer, the feel of conversations and crowded doorways still need human testing.

## Reproduce the automated visit

Use JDK 25 with an isolated ordinary terrain test profile. The test starts a new world and reopens it. The test entrypoint is excluded from the release.

```powershell
$env:CTA_TOWN_TEST = 'social'
try {
    .\gradlew.bat -PtownPreview -PgameTest runClient
} finally {
    Remove-Item Env:CTA_TOWN_TEST -ErrorAction SilentlyContinue
}
```

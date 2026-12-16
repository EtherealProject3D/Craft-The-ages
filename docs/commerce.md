# A day at market

**Craft the Ages · 0.3.0-preview.13 · Minecraft Java 26.3 · Fabric**

You can arrive with wheat, sell it to a baker, take a delivery job and pay for a room before dusk. Each town remembers its own supply, spending and property records. Living in the wilderness remains a complete progression path.

![Birchwick notice board with orders, work, stalls and plots](preview/townBoard.png)

## Your first coins

1. Restart Minecraft. Revisit a Preview 10, 11 or 12 settlement or start a new test world with structures enabled. Older town layouts need newly generated terrain. Keep the same optional furniture mods on an existing save.
2. For the [tour seed](settlements.md), use `777777` with commands enabled. Run `/gamemode spectator`, `/time set noon` and `/tp @s -6860 68 73 0 12`. Wait for the city to load. Switch to Creative or Survival on clear ground.
3. Right-click one of the three signs by the well. The first three entries are town orders. Hover to see payment. Bring the requested goods and click the entry once to deliver. Each order can be filled once per town per day across all players.
4. For a second way to start, bring wheat to the baker. Open **Town directory** on the board for approximate entrances. Walk to the baker and right-click at work. Use the orange wheat offer to sell. Normal items in your backpack and hotbar count.
5. Press **J** to find the town at the end of your journal. Press **F7** for a guided playtest. Your survival checklist is under **Survival**.

Prices use nickel coins, shown as **n**. **10 nickel = 1 gold**. Click **Exchange** to convert ten nickel into one gold, or right-click for the reverse. Shops make change automatically. Coins have no crafting or minting recipe.

## The town watch

Choose **Law & bounties** at the notice board to check your local record or accept a hunt. The innkeeper and baker also have a two-click **Steal bread** option in Survival. Confirming takes a loaf from the same stock that shops and tavern guests use. See [the law guide](law.md) for consequences and test steps.

## At the counter

![The innkeeper's menu with meals, produce and two guest rooms](preview/innTrade.png)

| Control | Result |
| --- | --- |
| Right-click a merchant | Trade while they are working, from tick 500 until 10,000. Allow time to walk to the workplace. |
| Sneak and interact | Ask for the resident's greeting. |
| Green price with a minus | Buy from the shop. The coins leave your purse. |
| Orange price with a plus | Sell to the shop. You receive coins. |
| Left or right mouse button on goods | Trade exactly one or five at the quoted unit price. |
| Hover | Check town stock, the merchant budget, discovery requirements and other details. |
| Prev or Next | Browse the smith's catalog or the directory. |

Keep a spare slot for purchases and change. Shops refuse altered goods such as renamed stacks. A full backpack, empty till or insufficient stock cancels the entire transaction. When someone else changes the town ledger, review the refreshed prices before clicking again. The menu closes if you walk away or the merchant goes off duty.

### What can I buy?

The 27 trading professions have different catalogs. Guards, clerks and other non-trading residents still offer greetings. A town's size sets the highest tier a smith can offer. Your own discoveries determine what you may buy or sell.

| Settlement | Smith's highest tier | Required discovery for that tier |
| --- | --- | --- |
| Hamlet | Copper | Open |
| Village | Bronze | Open |
| Market town | Iron | Smelt iron |
| Borough | Tool steel | Produce mild steel for mild steel goods and tool steel for tool steel goods |
| Walled city | Diamond | Discover a diamond |

Higher markets also carry lower tiers. A purchased item does not grant a manufacturing milestone. Tier checks apply in Creative as well. These are starting balance choices.

## Work, supply and standing

**Work for** on the notice board offers a daily job per player in each town. Accept at the board. Take the goods to the named worker before dawn and click **Deliver** during service. Look in the journal for the job day, amount and destination. Journal pages reflect your last interaction and keep the latest 48 towns.

Board orders and paid jobs count toward your local standing. Three deliveries earn **Neighbor**. Ten earn **Supplier** and two extra nickel per board order. Standing is separate in each town. There are no criminal records yet.

Shopkeepers share a local stockroom. A sale to one shop can replenish another. Businesses have a daily budget by profession, from 60 nickel in a hamlet to 140 in a city. Purchases add to that budget. Local prices vary with both location and supply. The server applies daily changes on demand when someone next uses a town service.

The first interaction after dawn settles outstanding days, up to seven days of catch-up. Stock moves gradually back toward half capacity through ordinary consumption and deliveries. Production depends on which professions are present. Examples include the miller turning wheat into flour, the baker turning flour into bread and the tanner turning cow hides into leather. Flour is a trade good in this preview. There is no new player crafting recipe.

## Evening at the inn

The innkeeper serves through the break until tick 12,500. Pay **6 nickel** to rent the blue or green bed upstairs until dawn. A player can rent one bed per town per night. Only the renter has ordinary sleep access. Creative bypasses the bed check. The fee covers the bed, and the room remains physically accessible to other visitors.

![Guests eating and drinking at a tavern table](preview/dining.png)

Watch guests gather with `/time set 10500`, then use `/time set 11200`. Give them 20 seconds to walk. On the tour seed, visit `/tp @s -6861 69 88 145 10` in Spectator. Run `/time set 11800` to see supper. Each seated tavern guest can take one available serving per day from town supplies. At 12,500 they leave for bed.

## A home and a business

**Homesteads** cost **100 nickel**. Look for an available plot on the board and travel to the sign. The first city sign on the tour seed is at `-6846 65 30`. Review the bounds and click twice to confirm. The deed is permanent, limited to one per player in each town. There is no resale or transfer yet.

A claim checks ordinary Survival block breaking, use and placement within the listed boundaries. Creative bypasses these checks. This is basic building etiquette for a cooperative preview. It does not cover every mod interaction, indirect effects such as fluids and explosions, or team permissions. On an existing world, check what is already built before claiming a plot.

**Market stalls** cost **10 nickel** to rent until relinquished. Four listings are available at each town board, with one stall per player per town.

1. Hold an ordinary market good such as wheat. Choose a free stall and pay the nonrefundable fee.
2. Select a unit price from 1 to 50 nickel. The buttons change it by one, or five with right-click. List the held stack. The stall keeps it until sold or withdrawn.
3. Other players can buy single units while you are away. At dawn a business can buy up to four units from each stall when supply is below three quarters, the item is on its buying list and the price fits its bid and budget. Try wheat at one nickel. There is no guaranteed buyer.
4. Collect proceeds in payments of up to 640 nickel. Click your listing to recover unsold goods. After withdrawing all stock and earnings, choose **Give up stall**.

Stalls support unmodified, non-tiered market goods. They do not support equipment, custom stacks, coin sales or taking control of an NPC workshop.

## In-game checklist

![Session 3 checklist and the Survival switch](preview/townTests.png)

Use **F7** for 43 checks across eight sections, including [Law and bounties](law.md). The two sessions keep separate marks and notes. **Save report** writes a local text file in `crafttheages-playtests` under the profile folder. Reports are never uploaded automatically.

## Automated playtest

Use JDK 25. Run from the project root in PowerShell.

```powershell
.\gradlew.bat -PtownPreview build
$env:CTA_TOWN_TEST = 'trade'
.\gradlew.bat -PtownPreview -PgameTest runClient
Remove-Item Env:CTA_TOWN_TEST
.\gradlew.bat -PtownPreview -PgameTest runClient
```

The trade run uses a temporary world, checks a real client purchase, and simulates a second server player for concurrent transactions and access checks. The full run covers the [town tour](town-preview.md), shifts, seating, supper and return trips. A live multiplayer server with two independent clients remains a separate test.

The local Preview 13 JAR tested with the copied Fabric profile has SHA-256 `ecbce749520517f77c20c252f14eeb50cd938a427e43f17a111d01a62ee64984`. Build output can differ across environments.

All vanilla structures remain disabled in the preview, including strongholds. Use a dedicated test world. Keep a world backup before upgrading or downgrading. Removing a content mod can lose modded items, records and blocks.

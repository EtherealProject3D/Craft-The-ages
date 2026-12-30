# Beta 3.1 Build 1.16 · The Living Economy

**Craft the Ages 0.4.0-beta.3.1-build.1.16 · Minecraft Java 26.3 · Fabric**

Go to the town board and choose **Work → Employment**. The list shows participating trades, the supplies for a shift, your pay and the coordinates of each door. Hover over a row for the operator and stock. Visit during work hours, from tick 500 to 10,000. The innkeeper serves until 12,500.

![Ravenbury’s employment board with pay and shop addresses](preview/employment.png)

## Your first bakery

1. Bring **3 flour and 1 charcoal**. Check the miller or water mill for flour. Choose **Talk** at the bakery, then **Back → Business → Work shift**. The town receives five loaves. You earn 21 nickel for an initial shift without a guildhall.
2. Return after dawn. Talk and work again. At one completed shift and three trust, you can confirm a **seven-day lease for 24 nickel**. The agreement covers bread at this counter. Baked potatoes, the building itself and the merchant’s home stay under town control.
3. Open **Stores**. Supply another three flour and one charcoal. **Make a batch** gives the shop five loaves to sell. **Collect goods** transfers the finished stock to the owner’s inventory. Leave some bread in stock for customers.
4. To automate production, open **Staff**, hire the baker, deposit 30 nickel and set a buying budget of 25 nickel. Revisit after dawn. Look for the last production report and check the costs under **Accounts**.
5. After three shifts and five trust, you can sign a **permanent purchase for 120 nickel**. The merchant retires from ownership and stays at the counter. A hired merchant can also make goods. Upgrading an active lease keeps the shop’s stock, cash, staff and partner. Unused days are not refunded.

You can buy directly when qualified. A lease counts the signing day and expires at the seventh dawn. Renew for seven more days during the final week. On expiry or voluntary surrender, the guild reopens the counter. **Business → Recover assets** returns remaining supplies, stock and cash to the former owner, even if a different player now runs the shop. Make room for everything. Recovery happens once, and you must collect assets before signing again at that shop.

## Shift and production recipes

| Counter | Bring for a batch | Finished goods |
| --- | --- | --- |
| Farmer or smallholder | 2 wheat seeds | 6 wheat |
| Miller or water miller | 4 wheat | 4 flour |
| Baker | 3 flour and 1 charcoal | 5 bread |
| Butcher | 1 intact cow carcass | 2 beef, plus 2 cow hides for town stock when space permits |
| Tanner | 2 cow hides | 2 leather |
| Innkeeper | 2 beef and 1 bread | 3 cooked beef |
| Sawyer | 2 oak logs | 8 oak planks |
| Carpenter | 8 oak planks | 1 chest |
| Blacksmith | 3 copper ingots and 1 charcoal | 1 copper pickaxe |

A paid shift supplies town stock. You provide one batch of ingredients and receive their base value plus two nickel, a bonus of up to five nickel for previous shifts and a further two if the town has a guildhall. Training is specific to a trade and town. Journeyman starts at three shifts and master at five. Each player can work one paid shift per town per day, shared with the older [guild workshop](beta-1.md#trades-and-workshops). An independent charter, stall and business contract can coexist.

Talking and completing a shift can each add one point of trust per day. Selling or buying at the counter uses the same daily business point as a shift. Local charges or banishment can block management. See [town life](town-life.md) for rebuilding trust.

## Stock, prices and payroll

![Staff screen showing a named baker, cash and the daily buying allowance](preview/staff.png)

- **Stores** can hold 64 of each input. Finished stock holds 32 units, or four copper pickaxes. The owner can adjust the local market price from 30% below to 50% above in ten-point steps. Prices round to whole nickel. The price follows market changes.
- **Staff** lets the owner hire the resident working at this shop. The resident keeps their normal daily routine. One automatic batch is possible each dawn. The shop uses stored materials first. It can buy missing materials from shared town stock within a daily allowance of 0–100 nickel. Wages cost another 3 nickel. No partial purchases or wages are charged for a failed batch. If the employee dies, hire their successor separately.
- **Accounts** shows the six latest entries and cumulative sales, costs and net cash earnings for the contract. Costs include the contract fee, purchased materials and wages. Deposits, withdrawals and the value of goods you supply or take home stay outside the net figure. Keep some cash for tomorrow’s payroll. The till holds 10,000 nickel.
- **Customers** buy your featured product from the regular merchant. Other offers still use the public market. At dawn a town can buy up to one batch for public stock if your price is at or below market, stock is below half capacity and the local till can afford it. An empty shop may miss sales.
- **Town life** draws on the same stores of food and raw materials. Employees save wages and buy food when they can afford it. Successful staffed batches can add up to three prosperity points per day across a town. A missing input can stop a production chain. Original local industries, regional deliveries and funded projects continue to operate.
- **Time away** is settled when the town ledger is next accessed. At most seven days of production are simulated. Lease expiry uses the actual date.

![The bakery ledger showing material costs and a paid shift](preview/accounts.png)

In this example, the bakery started the day with 40 nickel. The baker spent 19 on supplies and earned 3 in wages. That leaves 18 in the till. The net figure also includes the earlier lease and purchase.

## Two players

Use the same build on both clients and the server. The owner chooses **Staff → Next partner** with the second player within 32 blocks, then **Appoint partner**. One partner can stock materials, make goods and inspect the books. Only the owner controls hiring, prices, withdrawals, collection and the contract. This permission is separate from land access and guild partnerships.

Try a sale while the owner has Stores open. A stale transaction should refresh the screen and ask the owner to review the quote. Compare stock and coins, withdraw the proceeds once and reconnect. Revoke access while the partner still has the screen open. Check that the former partner cannot take actions.

## Playtesting

Use **F7 → Business** on ReTerraForged, or **F7 → Terrain → Business** on ordinary terrain. Existing towns support the new counters. For a disposable ordinary terrain test world, use seed `777777`. Enter Spectator before `/tp @s 5512 145 456 0 70`. Ravenbury’s bakery door is near `5542 120 449`. Switch to Survival on safe ground. Use `/time set noon` to find workers, then `/time add 24000` to advance one day at the same hour.

The automated business route uses a real local client and a simulated second server player. Two connected clients and long-term price balance still need player testing. To repeat the automated route on ordinary terrain with JDK 25, run

```powershell
$env:CTA_TOWN_TEST = 'business'
try {
    .\gradlew.bat -PtownPreview -PgameTest runClient
} finally {
    Remove-Item Env:CTA_TOWN_TEST -ErrorAction SilentlyContinue
}
```

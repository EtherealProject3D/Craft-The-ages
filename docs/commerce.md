# A day at market

**Craft the Ages · 0.4.0-beta.3.1-build.1.24 · Minecraft Java 26.3 · Fabric**

**Preview 2 world generation.** The fixed ordinary-terrain stops in this guide refer to earlier layouts. Existing settlements retain their surveys. For a new world use the [terrain field guide](terrain.md) and F7 → Travel → Locate. New town sizes, plots and addresses can differ.

**World selection** — The fixed coordinates here use ordinary terrain with ReTerraForged switched off. For Foxhill and Oakhill use the [ReTerraForged tour](terrain.md).

You can arrive with wheat, sell it to a baker, take a delivery job and pay for a room before dusk. Each town remembers its own supply, spending and property records. Living in the wilderness remains a complete progression path.

![Birchwick notice board with orders, work, stalls and plots](preview/townBoard.png)

## Your first coins

1. Restart Minecraft. Revisit a Preview 10–17 settlement or start a new test world with structures enabled. Older layouts need fresh terrain. For numbered signs, room labels, new interiors and larger homesteads, use a newly generated settlement. Existing towns retain their buildings. Keep the same optional furniture mods on an existing save.
2. For the [tour seed](settlements.md), use `777777` with commands enabled. Run `/gamemode spectator`, `/time set noon` and `/tp @s -6860 68 73 0 12`. Wait for the city to load. Switch to Creative or Survival on clear ground.
3. Right-click one of the three signs by the well. The first three entries are town orders. Hover to see payment. Bring the requested goods and click the entry once to deliver. Each order can be filled once per town per day across all players.
4. For a second way to start, bring wheat to the baker. Open **Map** on the board and select Baker in the directory. Walk to the baker and right-click at work. Use the orange wheat offer to sell. Normal items in your backpack and hotbar count.
5. Press **J** to find the town at the end of your journal. Press **F7** for a guided playtest. Your survival checklist is under **Survival**.

Prices use nickel coins, shown as **n**. **10 nickel = 1 gold**. Use **10n > 1g** to convert ten nickel into one gold. Use **1g > 10n** to make change. Shops make change automatically. Coins have no crafting or minting recipe.

## The board and map

**Orders** lists public requests. **Work** has your personal job, standing and service hours. **Map** shows the directory alongside a north-up street plan. **Law** opens warrants and bounties. **Stalls** lists the four rental spaces. **Land** shows vacant and claimed plots with their dimensions.

![Town directory and street plan with a selected destination](preview/townAtlas.png)

Pick a destination on the right to place the red marker and read its coordinates. The blue square marks the well. Brown areas are lots, pale lines are streets and the dark marks on the outskirts identify city gates. Page through the directory for shops, numbered stalls and plots. The map represents surveyed construction, so it will not reflect later player edits.

## The town watch

Use **Work → Employment** at the board for shift requirements, or open **Business** at a participating counter. See [shop contracts](business.md) for new inventory, prices and hiring rules.

Choose **Law** at the notice board to check your local record or accept a hunt. The innkeeper and baker also have a two-click **Steal bread** option in Survival. Confirming takes a loaf from public food stocks, even when a player holds the bakery contract. See [the law guide](law.md) for consequences and test steps.

## At the counter

![The baker greets a supplier and lists today's needs](preview/b313-baker.png)

| Control | Result |
| --- | --- |
| Right-click a merchant | Visit during the posted shift. Allow time for the merchant to walk to work. |
| Talk | Open [six conversation topics](town-life.md) from a shop or sneak and interact with an awake resident. |
| Green price with a minus | Buy from the shop. The coins leave your purse. |
| Browse wares | View the products you can buy. |
| Offer goods | Ask a specialist what they need and request a quote. |
| Qty 1 or Qty 5 | Switch the amount, then click a product. Both mouse buttons use the displayed quantity. Each visit starts at one. |
| Hover | Check town stock, the merchant budget, discovery requirements and other details. |
| Prev or Next | Browse the smith's catalog or the directory. |

Keep a spare slot for purchases and change. Shops refuse altered goods such as renamed stacks. A full backpack, empty till or insufficient stock cancels the entire transaction. When someone else changes the town ledger, review the refreshed prices before clicking again. The menu closes if you walk away or the merchant goes off duty.

### Selling supplies

Bring wheat or flour to a baker, logs to a carpenter, wild hides to a tanner or hops and bottles to a brewer. If you're carrying a mixed load, a warehouse storekeeper takes a broader range and generally pays less. Inns and taverns sell meals, drinks or lodging. Their posted jobs and player stalls still provide ways to supply them.

1. Stand inside the shop near the counter while the merchant is working. Check **Buying today** and the remaining budget. You can't supply the business from upstairs or the street.
2. Choose **Offer goods**. Pick a wanted item or a highlighted inventory stack. Check the unit price, maximum quantity and total. Use **+1**, **+5** or **Max** to adjust the amount.
3. Choose **Accept offer** to exchange goods for coins, or **Decline** to keep everything. If someone else has filled the order or spent the budget, check the updated quote.

![A baker offers a price for wheat before any goods change hands](preview/b313-quote.png)

Each profession in town shares its buying budget. Try again after dawn if it's spent. Regular suppliers can get better rates with a relationship score of three or ten local deliveries. A full stockroom can stop buying even if there's money left.

### What can I buy?

The 27 trading professions have different catalogs. Watch officers open the local law page. Non-trading residents can greet you. A town's size sets the highest tier a smith can offer. Your own discoveries determine what you may buy or sell.

| Settlement | Smith's highest tier | Required discovery for that tier |
| --- | --- | --- |
| Hamlet | Copper | Open |
| Village | Bronze | Open |
| Market town | Iron | Smelt iron |
| Borough | Tool steel | Produce mild steel for mild steel goods and tool steel for tool steel goods |
| City | Diamond | Discover a diamond |

Higher markets also carry lower tiers. A purchased item does not grant a manufacturing milestone. Tier checks apply in Creative as well. These are starting balance choices.

## Work, supply and standing

**Work for** on the notice board offers a daily job per player in each town. Accept under **Work**. Click **Deliver** at the worker during service or use **Deliver** at the board at any hour before dawn. The same contract can only pay once. Look in the journal for the job day, amount and destination. Journal pages reflect your last interaction and keep the latest 48 towns.

Board orders and paid jobs count toward your local standing. Three deliveries earn **Neighbor**. Ten earn **Supplier** and two extra nickel per board order. Standing is separate in each town. Warrants are tracked separately in [the town watch](law.md).

Shopkeepers share a local stockroom. A sale to one shop can replenish another. Businesses have a daily budget by profession, from 60 nickel in a hamlet to 140 in a city. Sales add coins to the till. The daily buying limit resets at dawn. Local prices vary with both location and supply. The server applies daily changes on demand when someone next uses a town service.

Daytime travelers and shoppers walk between storefronts and the well. Each can take one common item per town day, adding its price to the till. They leave at least four in stock. These visitors wear a selection of the existing resident outfits.

The first interaction after dawn settles outstanding days, up to seven days of catch-up. Basic supplies move gradually toward half capacity. Locally produced goods need actual batches or deliveries to refill shortages. Production depends on which professions are present. Examples include the miller turning wheat into flour, the baker using flour and charcoal for bread and the tanner turning cow hides into leather. Flour is a trade good in this preview. Players can sell [raw game and wild hides](wilderness.md) to butchers and tanners respectively.

## Evening at the inn

New inns have round-the-clock reception. Meals run from 06:00 until 22:00. Stand at the desk of the inn you want. For bar hours and games, see the [town guide](town-design.md). Pay **6 nickel** to rent the blue or green bed upstairs until dawn. A player can rent one bed per town per night. Both Creative and Survival require a paid rental. Guests can use the door and bed for their room until dawn. Unregistered visitors are returned to the hall. New inns label the doors. Check the coordinates on the offer in older inns.

Right-click a **Guest Ledger** and select **Sign ledger** to record your visit. You can add a public note of up to 48 characters. Each player can sign the same book once per game day. Use **Refresh** to see another player's entry. The book keeps up to 36 entries. Room rental is a separate transaction at reception.

For drinks, visit an open tavern between 16:00 and 02:00. Water is free wherever it's on tap. Wine needs a stocked [gold goblet counter](working-taverns.md#refit-a-bar-in-creative). [Table service](town-design.md#table-service) charges on delivery. Right-click to take food off the plate or pick up a drink. Staff clear the empty plate from the table. Finish your drink while seated to return the glass, tankard or goblet. At the bar, order from the keeper to receive purchases directly.

![Guests eating and drinking at a tavern table](preview/dining.png)

New towns stagger arrival and supper by resident or household. The older tour below uses the original schedule.

Watch guests gather with `/time set 10500`, then use `/time set 11200`. Give them 20 seconds to walk. On the tour seed, visit `/tp @s -6861 69 88 145 10` in Spectator. Run `/time set 11800` to see supper. Each seated tavern guest can take one available serving per day from town supplies. At 12,500 they leave for bed.

## A home and a business

**Homesteads** cost **100 nickel**. Look for an available plot under **Land** and travel to the sign. The first city sign on the tour seed is at `-6846 65 30`. Review the bounds and click twice to confirm. The deed is permanent, limited to one per player in each town. There is no resale or transfer yet.

Town protection covers public land, natural blocks, streets and buildings in Survival and Creative. Use your deed or ask the owner to run `/ages trust Name`. Use `/ages revoke Name` to end access. Once you own the plot, you can remove its sign and posts. The claim survives. Use `/ages invite Name` for entry, `/ages helper Name` for household use or `/ages trust Name` for construction. Guest rooms still require a rental. At least ten blocks under original ground and any lower street surface, tunnels are public, even beneath a deed. The rule applies to the entire town footprint. Explosions are filtered throughout the protected layer, including owned plots. Test indirect effects such as fluid spread, fire, pistons and third-party building tools separately.

**Market stalls** cost **10 nickel** to rent until relinquished. Four listings are available at each town board, with one stall per player per town. Look under the blue canopy for stalls 1 and 2 and the red canopy for 3 and 4. Open a listing from its sign, the barrel behind it or the board. In older towns use the two decorated barrels in each canopy.

1. Hold an ordinary market good such as wheat. Choose a free stall and pay the nonrefundable fee.
2. Select a unit price from 1 to 50 nickel. Select **Qty 1** or **Qty 5** to set the size of each price change. List the held stack. The stall keeps it until sold or withdrawn.
3. Other players can buy single units while you are away. At dawn a business can buy up to four units from each stall when supply is below three quarters, the item is on its buying list and the price fits its bid and budget. Try wheat at one nickel. There is no guaranteed buyer.
4. Collect proceeds in payments of up to 640 nickel. Click your listing to recover unsold goods. After withdrawing all stock and earnings, choose **Give up stall**.

Stalls support unmodified, non-tiered market goods. They do not support equipment, custom stacks, coin sales or shop management. Use the Business screen at the merchant for that.

## In-game checklist

**F7 → Beta tests** opens ten new field checks. Start with the [two-player guide](beta-1.md). It includes the guild, workshop controls, funding, shared claims and a suggested test budget.

**F7** opens nine player evaluations or resumes your last open check. Each has a prompt about how the game feels. Use **Player view** to return to the short list. The seven original town tour and fugitive checks remain in **All sections** alongside the nine evaluations and 32 automated checks.

![Player evaluation screen with nine tasks and the automated summary](preview/townTests.png)

| Try this | What to look for |
| --- | --- |
| Wildlife and Outlaw camp | How long do you search? Is the warning readable and the retreat comfortable? |
| Evening walk, Take a seat, Supper and Bedtime | Watch the streets, garden, tavern and lofts. Where do people bunch up, clip through furniture or look out of place? |
| Find a plot | Could your planned home and farm fit? Can you see the property line? |
| Trade routes and Wilderness | Is the trip profitable? Can you enjoy progression without a town? |

### Picking up where you left off

- Add notes before **Pass**. The next prompt stays within the current list. **Show passed** lets you review notes or mark a test **Untested**. **Hide passed** restores the shorter list.
- **All sections** keeps the original eight sections. Failed and skipped personal checks stay visible there even after a release passes the corresponding check. **Next failure** also finds automated failures. Use **Show passed** to open completed sections. **Survival** opens the separate Session 2 checklist.
- On first use in a new singleplayer world, the town checklist can hide passes from the most recently saved town checklist in the profile. **Prior** marks earlier passes. Notes and personal results stay with the original world.
- **Save report** writes a local text file in `crafttheages-playtests` under the profile folder. All 58 checks appear in the report, with personal marks, prior passes, release results and notes kept separate. Nothing uploads automatically.

### Reading the automated results

![Automated checks in the release](preview/automatedResults.png)

Beta 3 records 32 automated checks. The fixed-address tests recreate the Beta 1 survey on ordinary terrain using a fixture excluded from the release JAR. They exercise the current game logic at those historical addresses. The justice and terrain suites use the current generator. The terrain tests cover the new tour, ownership, guest access, checklist filters and other changes described in the [field guide](terrain.md). Results describe the tested mod version in disposable worlds. They do not run tests in your save. Hover for the test suite. A different release without matching results displays pending status. A personal failure always stays available for review.

| Suite | Checks | Main coverage |
| --- | ---: | --- |
| Trade | 20 | Single and bulk sales, change, currency exchange, budgets, full stock, invalid stacks, progression, contracts, reputation, dawn, rentals, property, stall purchases and closing, saving and reopening |
| Law | 7 | Theft, surrender, reconnecting in custody, livestock, patrols, pursuit, player capture, payment limits and sentencing |
| Wild | 3 | Carcass yields, cooking and shelter recipes, merchant purchases and reporting a captured outlaw |
| City | 1 | Returning to the same seated residents after their chunks unload |
| Checklist | 1 | Personal results, local report export, filters, notes, navigation and teleport links |

The server simulates a second player for cross-player transactions, duplicate payments, ownership and access checks. Two independently connected clients and long-term balance remain useful playtests.

### Teleport links

![Two separate destinations in a test instruction](preview/checklistLinks.png)

Click turquoise coordinates to close F7 and travel. Press F7 again to continue the same check. From **Sections**, choose **Travel** for tour stops, including hidden checks. Hover over a destination for its command. The links preserve the listed viewing angles and only move the person who clicked.

Use the Overworld on seed `777777` with structures enabled. Start in Spectator because several destinations are above the ground. On other seeds, the same coordinates can lead somewhere entirely different. Links require permission to use `/tp`. They do not change your game mode, run time commands or locate a structure for you.

## Automated playtest

Use JDK 25 and PowerShell 7 from the project root. Each run creates its own test world. Restart checks close the world and open the saved copy again. Use ordinary terrain without ReTerraForged. Set `CTA_TOWN_TEST` to `full` for the complete district and household tours, `justice` for the current town laws, or `forest` for the orchard and chopping block.

For a targeted change, choose only the affected routes and keep existing passing results for unchanged behavior. The full example below applies when all five town routes need testing.

```powershell
$version = '0.4.0-beta.3.1-build.1.24'
$logs = 'build/verification'
New-Item -ItemType Directory -Force -Path $logs | Out-Null
try {
    foreach ($route in 'trade','city','law','wild','checklist') {
        $env:CTA_TOWN_TEST = $route
        .\gradlew.bat --console plain -PtownPreview -PgameTest runClient *> "$logs/$route.log"
        if ($LASTEXITCODE -ne 0) { throw "Check $logs/$route.log" }
    }
} finally {
    Remove-Item Env:CTA_TOWN_TEST -ErrorAction SilentlyContinue
}
$results = @{
    Version = $version
    Trade = "$logs/trade.log"
    City = "$logs/city.log"
    Law = "$logs/law.log"
    Wild = "$logs/wild.log"
    Checklist = "$logs/checklist.log"
}
.\tools\Record-PlaytestResults.ps1 @results
```

The recording command requires all five routes to pass on the specified version. It stores only the outcomes in `src/preview/resources/ages-verification.json`. Keep logs local. For a partial run leave the record alone. F7 shows pending checks when the version differs. Use `-VerifyOnly` to compare existing release logs with the packaged results. Build with `.\gradlew.bat -PtownPreview build` and verify the packaged JAR by its hash.

The verified Beta 3.1 Build 1.24 preview JAR has SHA-256 `4c3e752edad5d8fd9595198a3197a16b751e184049946a5c099aed9b0f5ffa9c`. Build output can differ across environments.

All vanilla structures remain disabled in this preview, including strongholds. Use a dedicated test world. Keep a world backup before upgrading or downgrading. Removing a content mod can lose modded items, records and blocks.

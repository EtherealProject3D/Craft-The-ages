package ages.town;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.*;

final class TradeMenu extends ChestMenu {
    private final ServerPlayer player;
    private final ServerLevel level;
    private final Resident npc;
    private final BlockPos sign;
    private final Town town;
    private final SimpleContainer panel;
    private final int plot;
    private final String user;
    private final List<Market.Line> offers;
    private final SupplierMenu supply;
    private Ledger view;
    private ShopBook business;
    private boolean jobs;
    void row(int slot,Item item,String title,String... lines){icon(slot,item,title,INFO,lines);}
    private Enterprise managed(Ledger book,Market.Line line){
        if(!line.buying()||Enterprise.recipe(npc.trade())==null)return null;
        var e=new Enterprise(town,npc.trade(),book);
        return e.active()&&line.good()==e.recipe.product().good()?e:null;
    }
    private int page,roomOffset,stall=-1,price=1;
    private boolean directory,confirm,justice,stealing,bulk,conversation;
    private final boolean chatOnly;
    private String spoken="";
    private Warrant personal;
    private List<Warrant> posted=List.of();
    private static final int LISTINGS=14;
    private String notice="Hover for details";
    private static final int PAGE=21;
    private static final ChatFormatting BUY=ChatFormatting.GREEN,SELL=ChatFormatting.GOLD,INFO=ChatFormatting.AQUA;

    // The client sends button presses only. Inventory and ledger changes are
    // always made on the server, with no predicted item movement.
    static ChestMenu client(int id,net.minecraft.world.entity.player.Inventory inventory){
        return new ChestMenu(TownPreview.MARKET,id,inventory,new SimpleContainer(54),6){
            @Override public void clicked(int slot,int button,ContainerInput action,Player p){}
        };
    }
    static void talk(ServerPlayer p,Town town,Resident r){
        if(p.isSpectator()||Law.held(p)||r.getType()!=TownPreview.RESIDENT||r.pursuing)return;
        p.openMenu(new SimpleMenuProvider((id,inv,user)->
            new TradeMenu(id,p,town,r,null,-1,new SimpleContainer(54),true),r.getName()));
    }
    static void open(ServerPlayer player,Town town,Resident npc,BlockPos pos,int plot){
        String title=npc!=null?npc.trade().title:plot>=0?"Homestead":town.name+" market";
        player.openMenu(new SimpleMenuProvider((id,inv,user)->
            new TradeMenu(id,player,town,npc,pos,plot,new SimpleContainer(54),false),Component.literal(title)));
    }
    private TradeMenu(int id,ServerPlayer p,Town t,Resident r,BlockPos pos,int lot,SimpleContainer panel,boolean chatOnly){
        super(TownPreview.MARKET,id,p.getInventory(),panel,6);
        this.player=p;level=p.level();user=p.getStringUUID();
        town=t;npc=r;sign=pos;plot=lot;this.panel=panel;
        if(lot<=-2)stall=-2-lot;
        this.chatOnly=chatOnly;
        if(chatOnly)startChat();
        justice=Law.officer(npc);
        var lines=npc==null?List.<Market.Line>of():Market.offers(t,npc.trade(),Ledger.read(level,t).counts().getOrDefault("works",0)/2);
        if(tavernCounter())lines=Market.menu(level,town,bar());
        if(town.plan.restaurant()&&npc!=null){
            if(npc.trade()==Resident.Trade.INNKEEPER)lines=InnService.menu(level,town);
            if(npc.trade()==Resident.Trade.TAVERN)lines=lines.stream()
                .filter(l->Set.of("cider","wine","mead","water","grape_juice").contains(l.good().key())).toList();
        }
        offers=lines.stream().filter(Market.Line::buying).toList();
        var wanted=lines.stream().filter(l->!l.buying()).toList();
        supply=npc!=null&&Market.buysAtCounter(npc.trade())&&!wanted.isEmpty()?new SupplierMenu(t,npc,p,wanted):null;
        paint();
        Commerce.record(player,town,view);
    }
    @Override public boolean stillValid(Player p){
        if(p!=player||player.level()!=level||!p.isAlive()||p.isSpectator()||Law.held(player))return false;
        if(conversation)return npc.level()==level&&npc.isAlive()&&!npc.isSleeping()&&!npc.pursuing&&player.distanceToSqr(npc)<=36;
        if(npc!=null)return npc.level()==level&&(Law.officer(npc)?npc.isAlive()&&!npc.isSleeping():npc.serving())&&player.distanceToSqr(npc)<=36;
        if(town.plan.layout>=15&&stall>=0&&!Hours.stalls(level))return false;
        return player.distanceToSqr(sign.getX()+0.5,sign.getY()+0.5,sign.getZ()+0.5)<=36
            &&(Signboard.isSign(level.getBlockState(sign))||town.board(sign.north())||town.stallAt(sign)>=0);
    }
    @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
    private void icon(int slot,Item item,String title,ChatFormatting color,String... lines){
        var stack=new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal(title).withStyle(color));
        stack.set(DataComponents.LORE,new ItemLore(Arrays.stream(lines).map(s->(Component)Component.literal(s).withStyle(ChatFormatting.GRAY)).toList()));
        panel.setItem(slot,stack);
    }
    private static int place(int i){return 10+i%7+i/7*9;}
    private void startChat(){
        conversation=true;
        stealing=false;
        spoken=Conversation.welcome(player,npc,town);
    }
    boolean talkingTo(Resident r){return conversation&&npc==r;}
    private void conversation(){
        npc.listen();
        var m=Bonds.read(npc,player,town);
        icon(1,Items.WRITABLE_BOOK,npc.getName().getString(),INFO,
            npc.temper().label+" · "+npc.family(town)+" household",m.standing(),spoken,String.valueOf(m.score()));
        icon(10,npc.trade().sample(),"Work",INFO,"Ask about work and deliveries.");
        icon(11,Items.MAP,"Town news",INFO,"Ask about local changes.");
        icon(12,Items.CLOCK,"The day",INFO,"Talk about the weather or time.");
        icon(13,Items.STRAW_BED,"Home",INFO,"Ask about household and friends.");
        icon(14,Items.BOOK,"Memories",INFO,"What do they remember about you?");
        icon(15,Items.POPPY,"Apologize",INFO,"Make amends after a witnessed offense.");
        icon(47,Items.SPRUCE_DOOR,chatOnly?"Close":"Back",INFO);
        icon(49,Items.PAPER,"J  ·  People I know",INFO);
    }
    private void paint(){
        view=Ledger.read(level,town);
        panel.clearContent();
        if(conversation){conversation();return;}
        var purse=new Purse(player);
        if(jobs){employment();return;}
        if(business!=null){business.paint(this,view,purse,notice);return;}
        icon(0,Purse.NICKEL,"Purse  "+purse.balance()+" nickel",SELL,"10 nickel = 1 gold","Change is automatic.");
        if(town.plan.innWorkshop())icon(4,Items.MAP,InnWorkshop.title(town.plan.innIndex()),INFO,
            town.rooms.size()+" guest rooms · Reception open 24 hours","Meals served 06:00 to 22:00");
        else icon(4,Items.MAP,town.name+" / "+town.plan.size,INFO,"Notice board at "+(town.x-4)+", "+(town.z+3),"J for notes · /ages for council");
        icon(8,Purse.GOLD,"Get gold",SELL,"Exchange 10 nickel for 1 gold.");
        icon(7,Purse.NICKEL,"Get nickel",SELL,"Exchange 1 gold for 10 nickel.");
        if(npc!=null&&npc.getType()==TownPreview.RESIDENT)icon(3,Items.FEATHER,"Talk",INFO,"Speak with "+npc.getName().getString());
        if((npc!=null&&!justice&&!roomsOnly()&&(supply==null||supply.browsing()))||stall>=0)
            icon(5,Items.CHEST,"Qty "+(bulk?5:1),INFO,"Click to switch between 1 and 5.",
                stall<0?"Applies to purchases.":"Applies to stall price changes.");
        icon(49,Items.PAPER,notice,INFO,"Only standard, unmodified goods are accepted.","Payments use the hotbar and backpack.");
        if(justice)watch();
        else if(npc!=null)shop(purse);
        else if(plot>=0)homestead();
        else if(directory)directory();
        else if(stall>=0)stall();
        else board();
    }
    private void pages(int count){
        if(page>0)icon(45,Items.ARROW,"Previous page",INFO);
        if((page+1)*PAGE<count)icon(53,Items.ARROW,"Next page",INFO);
        icon(50,Items.BOOK,"Page "+(page+1)+" / "+((count+PAGE-1)/PAGE),INFO);
    }
    private boolean roomsOnly(){
        return npc!=null&&npc.trade()==Resident.Trade.INNKEEPER&&town.plan.layout>=15&&!Hours.kitchen(level);
    }
    private void rooms(){
        int first=town.innRoom(npc.workplace());
        if(first<0)return;
        if(town.plan.innWorkshop()){
            first+=roomOffset;
            if(town.rooms.size()>2)icon(40,Items.BOOK,"Rooms "+(first+1)+"–"+(first+2)+" of "+town.rooms.size(),INFO,
                first+2<town.rooms.size()?"Show the next two rooms":"Return to rooms 1 and 2");
        }
        for(int i=first;i<Math.min(first+2,town.rooms.size());i++){
            String owner=view.claims().get("room."+i);
            String label=town.plan.innWorkshop()?"Room "+(i+1):i==first?"Blue room":"Green room";
            icon(38+(i-first)*4,i==first?Items.BED.blue():Items.BED.green(),label+"   "+(owner==null?"6 n":user.equals(owner)?"Yours":"Taken"),INFO,
                owner==null?"Rent until dawn for 6 nickel":user.equals(owner)?"Your room until dawn":"Occupied",
                "Upstairs bed at "+town.coords(town.rooms.get(i)));
        }
    }
    private void shop(Purse purse){
        var role=npc.trade();
        if(role==Resident.Trade.INNKEEPER)rooms();
        if(roomsOnly()){
            icon(13,Items.CLOCK,"Night desk",INFO,"Rooms available around the clock.","Food and drink served from 06:00 to 22:00.");
            return;
        }
        if(npc.getType()==TownPreview.RESIDENT&&Enterprise.recipe(role)!=null)
            row(48,Items.LECTERN,"Business","Work a shift, lease this shop or manage it.");
        var job=Market.job(town,view.day());
        if(job.client()==role&&view.job(user).equals("taken"))
            icon(46,job.good().item(),"Deliver contract",SELL,job.count()+" x "+job.good().title(),
                "Payment  "+job.pay()+" nickel");
        if(supply!=null&&!supply.browsing()){
            supply.paint(this,view,purse);
            return;
        }
        icon(2,Items.EMERALD,"Buy from "+role.title,BUY,"Prices are in nickel.","Choose the quantity before buying.");
        if(supply!=null)row(6,Items.CHEST,"Offer goods","See what I need and ask for a price.");
        for(int i=0;i<PAGE&&page*PAGE+i<offers.size();i++){
            var line=offers.get(page*PAGE+i);
            var g=line.good();
            var firm=managed(view,line);
            int quantity=firm==null?view.stock(g):firm.num("finished");
            boolean unlocked=g.unlocked(player);
            String title="Buy  "+g.title()+"   "+(firm==null?line.price(town,view):firm.ask())+" n";
            icon(place(i),g.item(),title,!unlocked?ChatFormatting.RED:BUY,
                g.key().equals("water")?"Free water · One glass per serving":firm==null?"Town stock  "+quantity+" / "+g.capacity():firm.get("name")+" · Shop stock "+quantity+" / "+firm.limit(),
                !unlocked?"Locked. "+g.requires()+" first.":quantity==0?"Sold out":"Quantity "+(bulk?5:1));
        }
        if((role==Resident.Trade.INNKEEPER||role==Resident.Trade.BAKER)&&Law.eligible(player))
            icon(43,Items.BREAD,stealing?"Confirm theft":"Steal bread",ChatFormatting.RED,
                "Petty theft · 1 night","Steal one loaf from town stock.","Click twice to confirm.");
        pages(offers.size());
    }
    private int reward(Market.Order order){return order.reward()+(view.deliveries(user)>=10?2:0);}
    private void employment(){
        row(1,Items.BELL,town.name+"  /  Employment","Prosperity "+view.counts().getOrDefault("prosperity",0)+" / 100",
            "Residents spent "+view.counts().getOrDefault("local.spent",0)+" n in wages on meals");
        int slot=10;
        for(var plan:Enterprise.RECIPES){
            if(!town.has(plan.role()))continue;
            var e=new Enterprise(town,plan.role(),view);
            var goods=plan.product().good();
            String status=e.active()?e.get("name"):"Guild";
            row(slot++,goods.item(),plan.role().title,plan.ingredients(),e.pay(user)+" n",
                town.coords(town.shops.get(plan.role())),status+" · "+goods.title()+" "+(e.active()?e.num("finished"):view.stock(goods)));
        }
        row(47,Items.SPRUCE_DOOR,"Board");
    }
    private void board(){
        icon(1,Items.COMPASS,"Town board",INFO);
        for(int i=0;i<3;i++){
            var order=Market.order(town,view.day(),i);
            boolean filled=view.claims().containsKey("order."+i);
            icon(10+i,order.good().item(),(filled?"Filled  ":"Deliver  ")+order.count()+" x "+order.good().title(),filled?ChatFormatting.GRAY:SELL,
                filled?"Already filled today":"Reward  "+reward(order)+" nickel","Click to deliver here. New orders at dawn.");
        }
        var job=Market.job(town,view.day());
        String action=switch(view.job(user)){case "taken"->"Visit ";case "paid"->"Completed  ";default->"Work for ";};
        icon(13,job.good().item(),action+job.client().title,SELL,
            job.count()+" x "+job.good().title()+" for "+job.pay()+" nickel",
            "Deliver at work or here before dawn.",
            "Entrance near "+town.coords(town.shops.get(job.client())));
        if(view.job(user).equals("taken"))icon(46,job.good().item(),"Deliver contract",SELL,
            job.count()+" x "+job.good().title(),"Leave the goods here at any hour.");
        icon(14,Items.EMERALD,view.standing(user)+" at "+town.name,INFO,"Deliveries  "+view.deliveries(user),
            "3 deliveries for Neighbor, 10 for Supplier.","Suppliers get 2 extra nickel per board order.");
        icon(15,Items.WRITABLE_BOOK,"Town directory",INFO,"Find local businesses and their doorways.");
        row(17,Items.BELL,"Employment","See pay, supplies and shop locations.");
        if(town.plan.layout>=15)icon(16,Items.CLOCK,"Trading hours",INFO,"See each shop's hours in the directory.","Market stalls 07:00 - 18:00","Inns open all day · Meals 06:00 - 22:00","Taverns 16:00 - 02:00");
        else icon(16,Items.CLOCK,"Trading hours",INFO,"At work from 500 to 10,000.","Innkeeper also serves until 12,500.","This board stays open all day.");
        icon(20,Items.IRON_BARS,"Law & bounties",INFO,"Check warrants, surrender or hunt fugitives.");
        icon(19,Items.OAK_SIGN,"Market stalls",INFO,"1–2 under blue, 3–4 under red.","Rent until you give the stall back.");
        for(int i=0;i<4;i++){
            String key="stall."+i;
            var g=Market.goods.get(view.claims().get(key+".item"));
            String owner=view.claims().get("name."+key);
            icon(28+i,g==null?Items.BARREL:g.item(),"Stall "+(i+1)+(owner==null?"   Available":"   "+owner),INFO,
                owner==null?"Rent for 10 nickel":g==null?"No listing":g.title()+"   "+view.counts().get(key+".price")+" n each",
                (i<2?"Blue":"Red")+" canopy at "+town.coords(town.stalls.get(i)),"Click to view");
        }
        for(int i=0;i<town.openPlots(view);i++){
            var lot=town.plots.get(i);
            icon(35+i,Items.SPRUCE_FENCE,"Homestead "+(i+1),INFO,view.claims().getOrDefault("name.plot."+i,"Available for 100 nickel"),
                (lot.east()-lot.west()+1)+" x "+(lot.south()-lot.north()+1)+" blocks","Visit the sign at "+town.coords(lot.sign()));
        }
    }
    private void watch(){
        personal=Law.local(player,town);
        icon(4,Items.IRON_BARS,town.name+" / Town watch",INFO,"Warrants are local. Hunters travel.");
        var record=Exile.history(player).get(town.id);
        icon(10,Items.PAPER,personal==null?"No local warrant":personal.crime().title,INFO,
            record==null?"No prior sentences":record.status(),
            personal==null?"No outstanding charges":personal.crime().sentence(),"Theft or assault 1 night · livestock 2","Aggravated assault 2 · attacking guards 3",
            "Murder returns you to world spawn.");
        if(personal!=null)icon(11,Items.IRON_BARS,"Surrender",ChatFormatting.RED,personal.crime().sentence(),
            "Start serving your sentence now.");
        var job=Bounties.active(player);
        var paid=view.claims().get(Bounties.paid(player));
        if(job!=null)icon(12,Items.COMPASS,job.name(),SELL,job.fugitive()?"Search near the board":"Wanted player",
            "Board at "+town.coords(job.board()),"Right-click empty-handed before dawn.");
        if(job!=null)icon(13,Items.BARRIER,"Abandon bounty",INFO,"You will receive no reward.");
        else if(paid!=null)icon(12,Purse.NICKEL,"Bounty paid",SELL,paid,"New bounty at dawn.");
        else if(personal==null)icon(12,Items.MAP,"Hunt "+Bounties.name(town,view.day()),SELL,
            "Fugitive · "+Bounties.FEE+" nickel","Search near this board. Capture before dawn.",
            "Right-click empty-handed to collect.");
        String proof=player.getAttached(Bandit.PROOF);
        if(proof!=null)icon(14,Items.LEAD,"Report "+proof,SELL,"Collect "+Bandit.REWARD+" nickel for a camp capture.",
            "Shares the daily bounty limit.");
        else icon(14,Items.CAMPFIRE,"Outlaw camps",INFO,"Look for canvas shelters beyond town.",
            "Right-click an outlaw empty-handed.","Report one capture here for "+Bandit.REWARD+" nickel.");
        posted=Law.cases(level).values().stream().filter(a->!a.held()&&a.town().equals(town.id)&&!a.user().equals(user))
            .sorted(Comparator.comparingLong(Warrant::issued).thenComparing(Warrant::key)).toList();
        page=Math.min(page,Math.max(0,(posted.size()-1)/LISTINGS));
        for(int i=0;i<LISTINGS&&i+page*LISTINGS<posted.size();i++){
            var a=posted.get(i+page*LISTINGS);
            icon(place(i+7),Items.PAPER,a.name(),SELL,a.crime().title+" · "+a.reward()+" nickel",
                "Click to take this player bounty.","Right-click them empty-handed before dawn.");
        }
        if(page>0)icon(45,Items.ARROW,"Previous page",INFO);
        if((page+1)*LISTINGS<posted.size())icon(53,Items.ARROW,"Next page",INFO);
        if(npc==null)icon(47,Items.OAK_SIGN,"Back to market",INFO);
        icon(49,Items.PAPER,notice,INFO,"One payout per hunter per town per day.");
    }
    private String watchAction(int slot){
        if(slot==11&&personal!=null)return Law.arrest(player,personal)?"Surrendered":"Warrant changed.";
        if(slot==12)return Bounties.take(player,town,null);
        if(slot==13)return Bounties.cancel(player);
        for(int i=0;i<LISTINGS&&i+page*LISTINGS<posted.size();i++)
            if(slot==place(i+7))return Bounties.take(player,town,posted.get(i+page*LISTINGS));
        return "Warrants apply only in the issuing town.";
    }
    private record Pin(String title,Item sample,BlockPos pos){}
    private void directory(){
        var pins=new ArrayList<Pin>();
        town.gates.forEach((name,pos)->pins.add(new Pin(name,Items.SPRUCE_FENCE_GATE,pos)));
        if(town.plan.layout>=15){
            for(var site:town.premises){
                var role=site.role();
                boolean house=role==Resident.Trade.TOWNHOUSE||role==Resident.Trade.MANOR;
                String title=role==Resident.Trade.TAVERN?"Tavern":role==Resident.Trade.INNKEEPER?"Inn":role.title;
                if(town.plan.layout>=16&&!house)title=Establishments.name(town.plan,site.lot(),role)+" · "+Establishments.kind(role);
                pins.add(new Pin(title+" · "+(house?"Private home":Hours.label(role)),role.sample(),site.exit(town)));
            }
        }else town.shops.forEach((role,pos)->pins.add(new Pin(role.title,role.sample(),pos)));
        for(int i=0;i<town.stalls.size();i++)pins.add(new Pin("Stall "+(i+1),Items.BARREL,town.stalls.get(i)));
        for(int i=0;i<town.openPlots(view);i++)pins.add(new Pin("Homestead "+(i+1),Items.OAK_SIGN,town.plots.get(i).sign()));
        icon(1,Items.FILLED_MAP,"Directory",INFO,town.chart());
        for(int i=0;i<7&&page*7+i<pins.size();i++){
            var pin=pins.get(page*7+i);
            icon(10+i,pin.sample,pin.title,INFO,town.coords(pin.pos));
        }
        if(page>0)icon(45,Items.ARROW,"Previous page",INFO);
        if((page+1)*7<pins.size())icon(53,Items.ARROW,"Next page",INFO);
        icon(50,Items.BOOK,"Page "+(page+1)+" / "+((pins.size()+6)/7),INFO);
        icon(47,Items.OAK_SIGN,"Back to market",INFO);
    }
    private void homestead(){
        var lot=town.plots.get(plot);
        String owner=view.claims().get("name.plot."+plot);
        icon(13,Items.SPRUCE_FENCE,"Homestead "+(plot+1),INFO,"X "+lot.west()+" to "+lot.east()+"    Z "+lot.north()+" to "+lot.south(),
            "From "+(sign.getY()-6)+" to "+(sign.getY()+30)+" in height","Owner  "+(owner==null?"Unclaimed":owner),
            "After purchase you may remove the sign and posts.","Use /ages access to manage visitors.");
        if(plot>=town.openPlots(view)){
            icon(31,Items.BRICK,"Reserved for expansion",INFO,"Use /ages works to fund the next two projects.");
            return;
        }
        if(owner==null)icon(31,confirm?Items.EMERALD:Items.OAK_SIGN,confirm?"Confirm purchase":"Buy for 100 nickel",SELL,
            "Permanent purchase. No resale.","Click twice to accept.");
    }
    private String key(){return "stall."+stall;}
    private void stall(){
        String key=key(),owner=view.claims().get(key);
        icon(4,Items.OAK_SIGN,"Stall "+(stall+1)+" / "+(stall<2?"Blue":"Red")+" canopy / "+town.coords(town.stalls.get(stall)),INFO);
        icon(47,Items.OAK_SIGN,plot<=-2?"Close":"Back to market",INFO);
        if(owner==null){
            icon(13,Items.BARREL,"Rent stall "+(stall+1)+" for 10 nickel",SELL,"One stall per player in this town.","No recurring fee. No refund.");
            return;
        }
        boolean mine=user.equals(owner);
        var g=Market.goods.get(view.claims().get(key+".item"));
        int amount=view.counts().getOrDefault(key+".left",0);
        if(g!=null)icon(13,g.item(),g.title()+"   "+view.counts().get(key+".price")+" n each",BUY,
            "In stock  "+amount,mine?"Click to recover unsold stock":"Click to buy one");
        if(!mine)return;
        int cash=view.counts().getOrDefault(key+".cash",0);
        icon(31,Purse.GOLD,"Collect "+cash+" nickel",SELL);
        if(g==null){
            icon(11,Items.DYE.red(),"Lower price",INFO,"Decrease by the selected quantity.");
            icon(15,Items.DYE.lime(),"Raise price",INFO,"Increase by the selected quantity.");
            icon(13,Items.ITEM_FRAME,"List held stack for "+price+" n each",INFO,
                "Choose your main hand stack before opening.","Standard goods only. Local buyers check at dawn.");
            if(cash==0)icon(35,Items.SPRUCE_DOOR,"Give up stall",ChatFormatting.RED,"Your rental fee is nonrefundable.");
        }
    }
    @Override public void clicked(int slot,int button,ContainerInput action,Player p){
        if(!stillValid(p)||p.containerMenu!=this)return;
        if(slot>=0&&slot<54&&action==ContainerInput.PICKUP&&(button==0||button==1)
                &&getCarried().isEmpty()&&!panel.getItem(slot).isEmpty()){
            if(conversation){
                if(slot==47){
                    if(chatOnly||!Law.officer(npc)&&!npc.serving()){player.closeContainer();return;}
                    conversation=false;
                    notice="Hover for details";
                }else if(slot>=10&&slot<=15){
                    spoken=Conversation.answer(slot,player,npc,town,Ledger.read(level,town));
                }
                paint();
                broadcastFullState();
                return;
            }
            if(view!=Ledger.read(level,town)){
                notice="Market changed. Review the new price.";
                if(business!=null)business.stale();
                if(supply!=null)supply.stale();
            }
            else {
                var next=view.copy(view.day());
                var purse=new Purse(player);
                boolean businessClick=business!=null;
                boolean worked=businessClick&&business.working(slot);
                var result=act(slot,purse,next);
                if(p.containerMenu!=this)return;
                if(result==null){
                    purse.commit();
                    if(!businessClick&&justice&&slot==14)player.removeAttached(Bandit.PROOF);
                    next.save(level,town);
                    if(worked||!businessClick&&npc!=null&&npc.getType()==TownPreview.RESIDENT&&!justice
                        &&(slot==46||slot>=10&&slot<=34))Bonds.deal(npc,player,town);
                    Commerce.record(player,town,next);
                    notice="Done. Purse  "+purse.balance()+" n";
                }else notice=result;
            }
            paint();
            Commerce.message(player,notice);
        }
        broadcastFullState();
    }
    // A null result commits both private copies. A message discards both.
    private String act(int slot,Purse purse,Ledger next){
        if(slot!=43)stealing=false;
        if(slot==40&&business==null&&town.plan.innWorkshop()&&npc!=null&&npc.trade()==Resident.Trade.INNKEEPER){
            roomOffset=(roomOffset+2)%town.rooms.size();
            return "Rooms "+(roomOffset+1)+" and "+(roomOffset+2);
        }
        if(roomsOnly()&&slot!=38&&slot!=42&&slot!=3&&slot!=7&&slot!=8)return "The kitchen opens at 06:00.";
        if(supply!=null&&business==null&&(!supply.browsing()||slot==6)
                &&!(supply.welcome()&&(slot==3||slot==46||slot==48))){
            if(Law.local(player,town)!=null)return "Clear your warrant.";
            page=0;
            return supply.act(slot,purse,next);
        }
        if(jobs){
            if(slot==47)jobs=false;
            return "Town board";
        }
        if(business!=null){
            if(slot==47){business=null;return "Shop";}
            return business.act(slot,next,purse);
        }
        if(slot==48&&npc!=null&&npc.getType()==TownPreview.RESIDENT&&Enterprise.recipe(npc.trade())!=null){
            if(!Bonds.clear(player,town))return "Resolve local charges first.";
            business=new ShopBook(player,town,npc);
            return "Work with "+npc.getName().getString();
        }
        if(slot==7||slot==8){
            boolean gold=slot==8;
            if(!purse.take(gold?Purse.NICKEL:Purse.GOLD,gold?10:1))return gold?"You need 10 nickel.":"You need 1 gold.";
            return purse.give(gold?Purse.GOLD:Purse.NICKEL,gold?1:10)?null:Purse.FULL;
        }
        if(slot==45||slot==53){page+=slot==45?-1:1;return "Page "+(page+1);}
        if(slot==47){
            if(plot<=-2){player.closeContainer();return "Stall closed";}
            justice=false;page=0;directory=false;stall=-1;return "Market board";
        }
        if(justice&&slot==14){
            var proof=player.getAttached(Bandit.PROOF);
            if(proof==null)return "No camp captures to report.";
            if(!Law.eligible(player)||Law.held(player)||Law.local(player,town)!=null)return "Clear your local warrant first.";
            if(Bounties.active(player)!=null)return "Finish or abandon your active contract.";
            if(view.claims().containsKey(Bounties.paid(player)))return "Already paid here today.";
            if(!purse.earn(Bandit.REWARD))return Purse.FULL;
            next.claims().put(Bounties.paid(player),proof);
            return null;
        }
        if(slot==3&&npc!=null){startChat();return "Conversation";}
        if(justice)return watchAction(slot);
        if(slot==5){bulk=!bulk;return bulk?"Quantity  5":"Quantity  1";}
        if(slot==46){
            var job=Market.job(town,view.day());
            if(!view.job(user).equals("taken")||npc!=null&&npc.trade()!=job.client())return "No active job here.";
            if(!purse.take(job.good().item(),job.count()))return "Bring "+job.count()+" "+job.good().title()+".";
            if(!purse.earn(job.pay()))return Purse.FULL;
            next.claims().put("job."+user,"paid");
            next.counts().merge("delivered."+user,1,Integer::sum);
            next.change(job.good(),job.count());
            return null;
        }
        if(npc!=null){
            if(Law.local(player,town)!=null)return "Clear your warrant.";
            if(slot==43&&Law.eligible(player)&&(npc.trade()==Resident.Trade.INNKEEPER||npc.trade()==Resident.Trade.BAKER)){
                if(!stealing){stealing=true;return "Theft · click again to confirm.";}
                stealing=false;
                var bread=Market.goods.get("bread");
                if(view.stock(bread)==0)return "Sold out.";
                if(!purse.give(Items.BREAD,1))return Purse.FULL;
                next.change(bread,-1);
                Law.charge(player,town,Warrant.Crime.THEFT);
                return null;
            }
            if(npc.trade()==Resident.Trade.INNKEEPER&&(slot==38||slot==42)){
                int first=town.innRoom(npc.workplace()),room=first+roomOffset+(slot==38?0:1);
                if(first<0||room>=town.rooms.size()||!level.hasChunkAt(town.rooms.get(room)))return "Visit the inn first.";
                if(view.claims().containsKey("room."+room))return "Already rented.";
                for(int i=0;i<town.rooms.size();i++)if(user.equals(view.claims().get("room."+i)))return "You already have a room.";
                var bed=level.getBlockState(town.rooms.get(room));
                if(!(bed.getBlock() instanceof AbstractBedBlock)||bed.getValue(AbstractBedBlock.OCCUPIED))return "Bed unavailable.";
                next.claims().put("room."+room,user);
                return purse.pay(6);
            }
            for(int i=0;i<PAGE&&page*PAGE+i<offers.size();i++)if(slot==place(i))
                return trade(offers.get(page*PAGE+i),bulk?5:1,purse,next);
        }else if(plot>=0){
            if(slot==31){
                if(plot>=town.openPlots(view))return "Fund public works first.";
                if(!confirm){confirm=true;return "Click again to pay 100 nickel.";}
                for(int i=0;i<town.plots.size();i++)if(user.equals(view.claims().get("plot."+i)))return "You already own a plot here.";
                next.claims().put("plot."+plot,user);
                next.claims().put("name.plot."+plot,player.getName().getString());
                return purse.pay(100);
            }
        }else if(stall>=0)return listing(slot,bulk,purse,next);
        else if(!directory){
            if(slot==13){
                if(!view.job(user).equals("open"))return "One job per day. Check the journal.";
                next.claims().put("job."+user,"taken");
                return null;
            }
            if(slot==17){jobs=true;return "Employment";}
            if(slot==20){justice=true;page=0;return "Town watch";}
            if(slot==15){directory=true;return "Town directory";}
            if(slot>=28&&slot<32){
                if(town.plan.layout>=15&&!Hours.stalls(level))return "Market stalls open 07:00 - 18:00";
                stall=slot-28;price=1;return "Stall "+(stall+1);}
            if(slot>=10&&slot<=12){
                int i=slot-10;
                String key="order."+i;
                if(view.claims().containsKey(key))return "Already delivered today.";
                var order=Market.order(town,view.day(),i);
                if(!purse.take(order.good().item(),order.count()))return "Bring "+order.count()+" "+order.good().title()+".";
                if(!purse.earn(reward(order)))return Purse.FULL;
                next.counts().merge("delivered."+user,1,Integer::sum);
                next.claims().put(key,user);
                next.change(order.good(),order.count());
                return null;
            }
        }
        return "Hover for details";
    }
    // The grand inn shares its ledger with its bar. Only standalone taverns
    // borrow vessels from a physical shelf and require working taps.
    private boolean tavernCounter(){
        return npc!=null&&npc.trade()==Resident.Trade.TAVERN&&!town.plan.innWorkshop();
    }
    private Plan.Lot bar(){
        return town.premises.stream().filter(s->s.role()==Resident.Trade.TAVERN&&s.covers(town,npc.workplace()))
            .map(Hours.Site::lot).findFirst().orElse(null);
    }
    private String trade(Market.Line line,int n,Purse purse,Ledger next){
        var g=line.good();
        if(!g.unlocked(player))return g.requires()+" first.";
        var firm=managed(next,line);
        if(firm!=null){
            if(firm.owned(user))return "Collect your goods in Stores.";
            if(firm.num("finished")<n)return "Insufficient shop stock.";
            int price=n*firm.ask();
            if(firm.cash()+price>Enterprise.MAX_CASH)return "Shop till full.";
            String error=purse.pay(price);
            if(error!=null)return error;
            if(!purse.give(g.item(),n))return Purse.FULL;
            firm.add("finished",-n);
            firm.income(price,"Sold "+n+" "+g.title());
            return null;
        }
        int amount=n*line.price(town,view);
        int till=view.till(town,npc.trade());
        if(!g.key().equals("water")&&view.stock(g)<n)return "Need "+n+", stock "+view.stock(g)+". Check quantity.";
        String error=purse.pay(amount);
        if(error!=null)return error;
        if(tavernCounter()&&g.item() instanceof Tankards.Drink drink){
            // Resolve this keeper's own bar. Complete all purse checks before touching its shelves.
            if(!purse.give(Tankards.serving(g.item()),n))return Purse.FULL;
            var lot=bar();
            if(lot==null||BarLayout.tap(level,town,lot,g.key())==null)return "That tap is no longer available.";
            if(!Tankards.take(level,town,lot,n,drink.vessel))return "Not enough clean "+drink.vessel.plural+" at this bar.";
            if(player.containerMenu!=this){
                Tankards.put(level,town,lot,n,drink.vessel);
                return "Order cancelled.";
            }
        }else if(!purse.give(g.item(),n))return Purse.FULL;
        if(!g.key().equals("water"))next.change(g,-n);
        next.counts().put("till."+npc.trade(),till+amount);
        return null;
    }
    private String listing(int slot,boolean right,Purse purse,Ledger next){
        String key=key(),owner=view.claims().get(key);
        if(owner==null){
            if(slot!=13)return "Choose a stall.";
            for(int i=0;i<4;i++)if(user.equals(view.claims().get("stall."+i)))return "You already rent a stall here.";
            next.claims().put(key,user);
            next.claims().put("name."+key,player.getName().getString());
            return purse.pay(10);
        }
        var g=Market.goods.get(view.claims().get(key+".item"));
        int left=view.counts().getOrDefault(key+".left",0);
        int cash=view.counts().getOrDefault(key+".cash",0);
        if(!user.equals(owner)){
            if(slot!=13||g==null||left<=0)return "No goods for sale.";
            int unit=view.counts().get(key+".price");
            if(!g.unlocked(player))return "Locked.";
            if(cash>50000-unit)return "Seller must collect proceeds first.";
            String error=purse.pay(unit);
            if(error!=null)return error;
            if(!purse.give(g.item(),1))return Purse.FULL;
            next.counts().put(key+".cash",cash+unit);
            next.counts().put(key+".left",left-1);
            if(left==1)next.claims().remove(key+".item");
            return null;
        }
        switch(slot){
            case 11,15 -> {
                price=Math.clamp(price+(slot==11?-1:1)*(right?5:1),1,50);
                return "Unit price  "+price+" nickel";
            }
            case 13 -> {
                if(g!=null){
                    if(!purse.give(g.item(),left))return Purse.FULL;
                    next.claims().remove(key+".item");
                    next.counts().remove(key+".left");
                }else{
                    var held=player.getMainHandItem();
                    var good=Market.goods.values().stream().filter(a->a.tier()==0&&held.is(a.item())).findFirst().orElse(null);
                    if(good==null||!ItemStack.isSameItemSameComponents(held,new ItemStack(good.item())))return "Hold a standard market good.";
                    if(!purse.take(good.item(),held.getCount()))return "Check your stack.";
                    next.claims().put(key+".item",good.key());
                    next.counts().put(key+".left",held.getCount());
                    next.counts().put(key+".price",price);
                }
            }
            case 31 -> {
                if(cash==0)return "No earnings yet.";
                int amount=Math.min(640,cash);
                if(!purse.earn(amount))return Purse.FULL;
                next.counts().put(key+".cash",cash-amount);
            }
            case 35 -> {
                if(g!=null||cash!=0)return "Clear the stall first.";
                next.claims().remove(key);
                next.claims().remove("name."+key);
                stall=-1;
            }
            default -> {return "Select a stall action.";}
        }
        return null;
    }
}

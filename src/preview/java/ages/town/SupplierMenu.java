package ages.town;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/**
 * The merchant buys specific supplies. Selecting an item only requests a quote.
 * The price, stock and payment are checked again against the server's ledger
 * before a separate Accept action can transfer anything.
 */
final class SupplierMenu {
    private final Town town;
    private final Resident merchant;
    private final ServerPlayer seller;
    private final List<Market.Line> wanted;
    private enum View { WELCOME, WARES, SUPPLIES, QUOTE }
    private View screen=View.WELCOME;
    private Market.Line selected;
    private int quantity,quoted;

    SupplierMenu(Town town,Resident merchant,ServerPlayer seller,List<Market.Line> wanted){
        this.town=town;this.merchant=merchant;this.seller=seller;this.wanted=wanted;
    }
    boolean browsing(){return screen==View.WARES;}
    boolean welcome(){return screen==View.WELCOME;}
    void stale(){
        if(screen==View.QUOTE)screen=View.SUPPLIES;
    }

    // Require a shift, the assigned premises and the counter floor on both sides
    // of the trade. A customer upstairs or outdoors cannot supply through a wall.
    private boolean atCounter(){
        var work=merchant.workplace();
        var here=seller.blockPosition();
        if(work==null||!merchant.serving()||!Hours.open(merchant.trade(),seller.level())
                ||Math.abs(here.getY()-work.getY())>1||here.distSqr(work)>25)return false;
        for(var site:town.premises)if(site.role()==merchant.trade()&&site.covers(town,work))
            return site.covers(town,here)&&site.covers(town,merchant.blockPosition())
                &&!site.home(Hours.u(town,site.lot(),here),here.getY()-site.lot().y(),Hours.v(town,site.lot(),here));
        return false;
    }
    private boolean preferred(Ledger book){
        return book.deliveries(seller.getStringUUID())>=10||Bonds.read(merchant,seller,town).score()>=3;
    }
    private int bid(Market.Line line,Ledger book){
        int ask=line.good().price(town,book);
        int base=merchant.trade()==Resident.Trade.WAREHOUSE?Math.max(1,ask*2/5):line.price(town,book);
        return preferred(book)?Math.min(ask-1,base+1):base;
    }
    private int demand(Market.Line line,Ledger book){
        var g=line.good();
        if(!g.unlocked(seller))return 0;
        return Math.min(g.capacity()-book.stock(g),book.budget(town,merchant.trade())/bid(line,book));
    }
    private String limit(Market.Line line,Ledger book){
        var g=line.good();
        if(!g.unlocked(seller))return g.requires()+" first.";
        if(book.stock(g)>=g.capacity())return "Town stock is full.";
        if(demand(line,book)==0)return "My buying budget is spent. Try tomorrow.";
        return "I'll take up to "+demand(line,book)+" at "+bid(line,book)+" nickel each.";
    }
    private static int index(int i){return 10+i;}
    void paint(TradeMenu menu,Ledger book,Purse bag){
        var role=merchant.trade();
        String name=merchant.getName().getString();
        String budget="Budget  "+book.budget(town,role)+" nickel";
        menu.row(6,Items.CHEST,"Offer goods",budget,"See what I need and ask for a price.");
        menu.row(2,Items.EMERALD,"Browse wares","See my prices.");
        if(screen==View.WELCOME){
            String words=role==Resident.Trade.WAREHOUSE?"We buy mixed cargo here. A specialist may pay you more.":role.greeting;
            var needs=wanted.stream().filter(line->demand(line,book)>0).map(line->line.good().title()).toList();
            String today=needs.isEmpty()?"I have all the supplies I need today.":
                "Buying today   "+String.join(", ",needs.subList(0,Math.min(needs.size(),3)))+(needs.size()>3?"…":"");
            menu.row(1,Items.NAME_TAG,name,words+" What can I do for you?",Hours.label(role),
                atCounter()?today:"Come to the counter to offer supplies.");
            menu.row(47,Items.SPRUCE_DOOR,"Goodbye");
            return;
        }
        menu.row(47,Items.SPRUCE_DOOR,"Back");
        if(screen==View.SUPPLIES){
            menu.row(1,Items.BUNDLE,name,budget,preferred(book)?"Preferred rates":"Standard rates");
            for(int i=0;i<wanted.size();i++){
                var line=wanted.get(i);
                var g=line.good();
                int count=bag.count(g.item());
                menu.row(index(i),g.item(),g.title(),limit(line,book),
                    "In your bag  "+count+"   /   Town stock  "+book.stock(g)+" / "+g.capacity(),
                    String.valueOf(bid(line,book)),String.valueOf(demand(line,book)));
            }
            return;
        }
        var good=selected.good();
        int max=Math.min(demand(selected,book),bag.count(good.item()));
        menu.row(1,Items.PAPER,name,"I'll pay "+(quantity*quoted)+" nickel for "+quantity+" "+good.title().toLowerCase(java.util.Locale.ROOT)+".",
            quoted+" n each   /   You have "+bag.count(good.item())+"   /   I need up to "+demand(selected,book));
        menu.row(10,good.item(),quantity+" x "+good.title());
        if(quantity>1)menu.row(11,Items.ARROW,"-1");
        if(quantity<max){
            menu.row(12,Items.ARROW,"+1");
            menu.row(13,Items.ARROW,"+5");
            menu.row(14,Items.ARROW,"Max");
        }
        menu.row(31,Purse.NICKEL,"Accept offer");
        menu.row(47,Items.SPRUCE_DOOR,"Decline");
    }

    String act(int slot,Purse bag,Ledger book){
        if(slot==47){
            if(welcome()){seller.closeContainer();return "Goodbye";}
            screen=screen==View.QUOTE?View.SUPPLIES:View.WELCOME;
            return "No goods exchanged.";
        }
        if(slot==2){screen=View.WARES;return "Choose your purchases.";}
        if(!atCounter())return "Bring supplies to my counter during work hours.";
        if(slot==6){screen=View.SUPPLIES;return "Choose an item to ask for a price.";}
        if(screen==View.SUPPLIES&&slot>=index(0)&&slot<index(wanted.size())){
            var line=wanted.get(slot-index(0));
            if(demand(line,book)==0)return limit(line,book);
            if(bag.count(line.good().item())==0)return "Bring standard "+line.good().title().toLowerCase(java.util.Locale.ROOT)+".";
            selected=line;quoted=bid(line,book);quantity=1;screen=View.QUOTE;
            return "Check the quantity and total before accepting.";
        }
        if(screen!=View.QUOTE)return "What can I do for you?";
        var g=selected.good();
        int max=Math.min(demand(selected,book),bag.count(g.item()));
        if(max<quantity||bid(selected,book)!=quoted){
            stale();
            return "Offer changed. Please request a fresh price.";
        }
        if(slot!=31){
            quantity=switch(slot){
                case 11 -> Math.max(1,quantity-1);
                case 12 -> Math.min(quantity+1,max);
                case 13 -> Math.min(quantity+5,max);
                case 14 -> max;
                default -> quantity;
            };
            return "Check the quantity and total before accepting.";
        }
        int payment=quantity*quoted;
        if(!bag.take(g.item(),quantity))return "You need more goods.";
        if(!bag.earn(payment))return Purse.FULL;
        book.change(g,quantity);
        book.spend(town,merchant.trade(),payment);
        screen=View.SUPPLIES;
        return null;
    }
}

package ages.town;

import static ages.town.Resident.Trade.*;

// Layout order, not generation order, chooses the names. Chunk boundaries,
// reloading a world and opening a map must not roll a new name.
final class Establishments {
    private Establishments(){}
    static String town(Plan p){
        String[] first={"Ash","Birch","Elder","Thorn","Oak","Fox","Raven","Heather","High","Stone","Alder","Briar","Kings","Willow","Grey","Hart"};
        String[] last={"ford","bridge","stead","wick","mere","field","brook","bury","combe","haven","wood","gate","wall","hall","fell","hill"};
        return first[(int)(p.seed&15)]+last[(int)((p.seed>>>8)&15)];
    }
    private static final String[] PUBS={"The Silver Hart","The Fox & Fir","The Tipsy Wagon","The Rusty Anvil",
        "The Golden Griffin","The Lantern & Oak","The Copper Stag","The Singing Raven","The Broken Wheel",
        "The Merry Badger","The Crow & Crown","The Wandering Bard","The Old Huntsman","The Red Lion"};
    private static final String[] INNS={"The Sleeping Stag","The Welcoming Hearth","The White Heron","The Wayfarer","The Swan & Star"};
    static String name(Plan p,Plan.Lot l,Resident.Trade job){
        int roll=(int)(p.seed^(p.seed>>>32));
        if(job==TAVERN)return PUBS[Math.floorMod(roll+p.taverns.indexOf(l),PUBS.length)];
        if(job==INNKEEPER)return INNS[Math.floorMod(roll+1+p.inns.indexOf(l),INNS.length)];
        String[] names=switch(job){
            case SMITH -> pair("The Iron Raven","Anvil & Ash");
            case BAKER -> pair("The Golden Crust","The Flour Mill");
            case BUTCHER -> pair("The Fat Boar","The Red Cleaver");
            case CARPENTER -> pair("The Crooked Oak","Beam & Brace");
            case STORE -> pair("Merchant's Chest","The Brass Scale");
            case APOTHECARY -> pair("The Silver Mortar","Sage & Thyme");
            case TAILOR -> pair("The Golden Needle","Hem & Thread");
            case GROOM -> pair("The Painted Mare","The Lucky Shoe");
            case BREWERY -> pair("The Copper Kettle","Hop & Barley");
            case JEWELER -> pair("The Gilded Rose","Silver & Stone");
            case FISHERY -> pair("The Blue Trout","Hook & Line");
            case BOOKSHOP -> pair("The Quill & Ink","The Bound Leaf");
            case WEAVER -> pair("The Spindle","The Blue Loom");
            case GROCER -> pair("The Pear Tree","Apple & Fig");
            case FLORIST -> pair("The Wild Rose","The Lilac Basket");
            case TANNERY -> pair("The Stout Hide","The Russet Fox");
            case TREASURY -> pair("Crown Treasury","Royal Treasury");
            case MILLER,WATERMILL -> pair("White Mill","Stone Mill");
            case SAWMILL -> pair("The Split Pine","The Long Saw");
            case FARMER,HERDER,COOP,FARMSTEAD -> pair("Clover Fields","Briar Hill");
            case GUARD -> pair("Town Watch","City Watch");
            case CLERK -> pair("Town Hall","Guild Hall");
            case SEXTON -> pair("All Saints","The Old Chapel");
            default -> null;
        };
        return names==null?town(p):names[Math.floorMod(roll+l.style()+job.ordinal(),names.length)];
    }
    static String kind(Resident.Trade job){
        return switch(job){
            case TAVERN -> "Tavern"; case INNKEEPER -> "Inn"; case GROOM -> "Stables";
            case SMITH -> "Smithy"; case BAKER -> "Bakery"; case STORE -> "General Store";
            case BREWERY -> "Brewery"; case LIBRARY -> "Library"; case BOOKSHOP -> "Bookshop";
            case WAREHOUSE -> "Warehouse"; case BARRACKS -> "Barracks"; case GRANARY -> "Granary";
            case COURT -> "Court";case BOUNTY -> "Bounty Office"; case TREASURY -> "Treasury";
            case TANNERY -> "Tannery"; case SAWMILL -> "Sawmill"; case WATERMILL -> "Watermill";
            default -> job.title;
        };
    }
    private static String[] pair(String a,String b){return new String[]{a,b};}
}

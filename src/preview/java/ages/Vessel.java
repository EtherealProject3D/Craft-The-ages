package ages;

/** One counter holds one kind of barware, independent of the drink's recipe. */
public enum Vessel {
    TANKARD("empty_tankard","tankards"),
    GLASS("empty_glass","glasses"),
    GOBLET("empty_goblet","gold goblets");

    public final String emptyId,plural;
    public final int capacity=4;

    Vessel(String emptyId,String plural){
        this.emptyId=emptyId;
        this.plural=plural;
    }
    public static Vessel forDrink(String drink){
        if(drink.equals("wine"))return GOBLET;
        return Beverages.glass(drink)?GLASS:TANKARD;
    }
    public static Vessel forEmpty(String id){
        for(var vessel:values())if(vessel.emptyId.equals(id))return vessel;
        return null;
    }
}

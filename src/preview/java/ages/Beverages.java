package ages;

import java.util.List;

/** Tavern styles use the same order as TavernPlot. Both sizes of tap serve the same drink. */
public final class Beverages {
    private Beverages(){}
    public static final List<String> GLASSES=List.of("water","milk","apple_juice","grape_juice","berry_juice","lemonade");
    public static final List<String> ALCOHOL=List.of("ale","cider","wine","mead");
    private static final List<List<String>> MENUS=List.of(
        List.of("ale","cider","mead","water","milk","apple_juice"),
        List.of("ale","cider","wine","water","grape_juice","apple_juice"),
        List.of("ale","cider","wine","mead","water","milk","berry_juice"),
        List.of("ale","cider","mead","water","apple_juice","berry_juice"),
        List.of("cider","wine","mead","water","grape_juice","berry_juice","lemonade"));
    public static List<String> drinks(int theme){
        return theme>=0&&theme<MENUS.size()?MENUS.get(theme):List.of("ale","cider","wine");
    }
    public static boolean glass(String drink){return GLASSES.contains(drink);}
    public static String cask(String drink){return drink.equals("ale")?"tapped_cask":drink+"_cask";}
    public static String dispenser(String drink){
        return switch(drink){
            case "water"->"water_cistern";
            case "milk"->"milk_churn";
            default->drink+"_dispenser";
        };
    }
    public static boolean matches(String drink,String blockID){
        return cask(drink).equals(blockID)||glass(drink)&&dispenser(drink).equals(blockID);
    }
}

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import javax.imageio.ImageIO;

/** The same enamel seals identify a drink on the cellar rack and at the counter. */
final class BeverageCatalog {
    private BeverageCatalog(){}
    private static final String OAK=MedievalCatalog.O, SPRUCE=MedievalCatalog.W,
        DARK=MedievalCatalog.D, BRASS=MedievalCatalog.G, IRON=MedievalCatalog.F,
        WHITEWOOD="@whitewashed_staves", STEEL="@pewter", STONE=MedievalCatalog.P;

    private record Finish(String wood,String hoop,String stripe,String seal){}
    private static Finish finish(String drink){
        return switch(drink){
            case "ale" -> new Finish(OAK,"polished_blackstone","yellow_wool","wheat");
            case "wine" -> new Finish(DARK,"@aged_brass","purple_wool","cask_goblet");
            case "cider" -> new Finish("birch_planks","copper_block","green_wool","cask_apple");
            case "mead" -> new Finish("bamboo_planks",BRASS,"orange_wool","cask_honeycomb");
            case "water" -> new Finish(WHITEWOOD,STEEL,"light_blue_wool","cask_drop");
            case "milk" -> new Finish(WHITEWOOD,STEEL,"white_wool","cask_milk");
            case "apple_juice" -> new Finish(WHITEWOOD,STEEL,"@apple_glaze","cask_apple");
            case "grape_juice" -> new Finish(WHITEWOOD,STEEL,"@grape_glaze","cask_grapes");
            case "berry_juice" -> new Finish(WHITEWOOD,STEEL,"@berry_glaze","cask_berries");
            case "lemonade" -> new Finish(WHITEWOOD,STEEL,"@lemon_cordial","cask_lemon");
            default -> throw new IllegalArgumentException("Unknown drink "+drink);
        };
    }
    private static void box(String material,double x,double y,double z,double X,double Y,double Z){
        MedievalCatalog.b(material,x,y,z,X,Y,Z);
    }
    private static void badge(String seal,double y,double z,double size){
        double r=size/2;
        MedievalCatalog.motif("@aged_brass",seal,"north",8-r,y,z-.25,8+r,y+size,z);
    }

    // Three stepped courses produce a round section without intersecting the next block.
    private static void course(String wood,double bulge,double front,double back){
        box(wood,2-bulge,6-bulge,front,14+bulge,12+bulge,back);
        box(wood,3-bulge,4-bulge,front,13+bulge,14+bulge,back);
        box(wood,5-bulge,3-bulge,front,11+bulge,15+bulge,back);
    }
    static void cask(String drink){
        var f=finish(drink);
        course(f.wood,0,3,16);
        // Recessed head, two iron or brass hoops and a painted stripe behind the front hoop.
        box(f.wood,3.5,5,2.5,12.5,13,3);
        course(f.stripe,.125,6,7.25);
        for(double z:new double[]{4,13}){
            course(f.hoop,.375,z,z+1.125);
            for(int x:new int[]{2,11}){
                box(DARK,x,0,z-.5,x+3,4,z+1.625);
                box(SPRUCE,x,4,z-.5,x+2,5.75,z+1.625);
            }
            box(DARK,1.5,.5,z-.5,14.5,2.5,z+1.625);
            for(double x:new double[]{1.5,14.375})box("@aged_brass",x,8.5,z+.125,x+.125,9.5,z+1);
        }
        // A pale ferrule also distinguishes juice from cider or wine when only the end shows.
        String edge=f.wood.equals(WHITEWOOD)?IRON:f.hoop;
        box(edge,4.75,8.125,2.25,11.25,14.625,3);
        badge(f.seal,8.375,2.25,6);
        tap(2.5,6);
    }
    private static void tap(double z,double y){
        box("@aged_brass",6.875,y-.75,z-.5,9.125,y+1,z);
        box(BRASS,7.5,y-.375,z-2.25,8.5,y+.5,z-.5);
        box("@aged_brass",7.375,y-1.125,z-2.375,8.625,y-.375,z-1.375);
        box(BRASS,7.75,y+.5,z-1.5,8.25,y+1.25,z-1);
        box(DARK,6.625,y+1.25,z-1.625,9.375,y+1.75,z-.875);
    }
    static void dispensers(){
        materials();
        seals();
        MedievalCatalog.ornament("water_cistern");
        cistern();
        MedievalCatalog.ornament("milk_churn");
        churn();
        for(String fruit:new String[]{"apple","grape","berry"}){
            MedievalCatalog.ornament(fruit+"_juice_dispenser");
            crock(fruit);
        }
        MedievalCatalog.ornament("lemonade_dispenser");
        lemonade();
    }
    // Countertop vessels are centred half a unit back, leaving clearance for the tap.
    private static void round(String material,double radius,double y,double Y){
        double r=radius-.875;
        box(material,8-radius,y,8.5-r,8+radius,Y,8.5+r);
        box(material,8-r,y,8.5-radius,8+r,Y,8.5+radius);
    }
    private static void cistern(){
        round(STONE,6,0,1.25);
        round("smooth_stone",5.5,1.25,9.5);
        round(STONE,5.75,1.25,2);
        round(STONE,6,9.5,10.5);
        for(double x:new double[]{2.75,12.25})for(double z:new double[]{3.375,12.625})
            box(STONE,x,2,z,x+1,9.5,z+1);
        round("light_blue_terracotta",5.625,8,8.5);
        badge("cask_drop",5.25,3,4);
        tap(3,3.375);
        round(OAK,5.375,10.5,11.25);
        for(double x:new double[]{4,11})box(DARK,x,11.25,4,x+1,11.5,13);
        box(SPRUCE,7,11.25,7.5,9,11.875,9.5);
    }
    private static void churn(){
        round(STEEL,4.625,0,.75);
        round(IRON,4.375,.75,9);
        round(STEEL,4.5,1,1.5);
        round(STEEL,4.5,8.5,9.25);
        round(IRON,3.875,9.25,10.25);
        round(IRON,3.25,10.25,11.125);
        round(STEEL,2.75,11.125,12.625);
        round("sandstone_top",3.375,12.625,13.5);
        round("birch_planks",2.5,13.5,14);
        box(STEEL,7,14,7.875,9,14.75,9.125);
        for(double x:new double[]{1.75,12.25}){
            for(double z:new double[]{6.5,9.875})box(STEEL,x,8.5,z,x+2,9.125,z+.625);
            double grip=x<8?x:x+1.375;
            box(DARK,grip,8.5,7.125,grip+.625,9.125,9.875);
        }
        badge("cask_milk",4.75,4.125,3.625);
        tap(4.125,2.875);
    }
    private static void crock(String fruit){
        var f=finish(fruit+"_juice");
        // Broad apple crock, tall wine-purple amphora and squat berry jar.
        double shoulder=switch(fruit){case "apple"->9.875;case "grape"->11.5;default->9;};
        double radius=switch(fruit){case "apple"->5;case "grape"->4.5;default->5.375;};
        round("@aged_brass",radius-1.25,0,.625);
        round(f.stripe,radius-1,.625,1.625);
        round(f.stripe,radius-.5,1.625,2.375);
        round(f.stripe,radius,2.375,shoulder);
        round("@aged_brass",radius+.125,shoulder-.625,shoulder-.25);
        round(f.stripe,radius-.5,shoulder,shoulder+.75);
        round(f.stripe,radius-1.25,shoulder+.75,shoulder+1.375);
        round(f.stripe,radius-2,shoulder+1.375,shoulder+2.375);
        round("@aged_brass",radius-1.625,shoulder+2.375,shoulder+2.875);
        round(SPRUCE,radius-1.875,shoulder+2.875,shoulder+3.375);
        round(BRASS,.9375,shoulder+3.375,shoulder+4);
        double size=Math.min(4.875,shoulder-5.125);
        badge(f.seal,4.875,8.5-radius,size);
        tap(8.5-radius,3);
        if(fruit.equals("grape"))for(double x:new double[]{1.75,12}){
            box(f.stripe,x,9,7.75,x+2.25,10,9.25);
            box(f.stripe,x,11.5,7.75,x+2.25,12.5,9.25);
            double grip=x<8?x:x+1.5;
            box(f.stripe,grip,10,7.75,grip+.75,11.5,9.25);
        }
    }
    private static void lemonade(){
        for(double x:new double[]{3.5,10.75})for(double z:new double[]{4,11.25})
            box(DARK,x,0,z,x+1.75,2.25,z+1.75);
        round(SPRUCE,5.25,2.25,3.25);
        box("@aged_brass",3.5,3.25,4,12.5,3.875,13);
        // Four thin glass panels leave a gap around the liquid so hidden-face
        // elimination keeps the lemon slices, mint and visible fill level.
        for(double z:new double[]{4,12.875})pane(3.5,z,12.5,z+.125);
        for(double x:new double[]{3.5,12.375})pane(x,4.125,x+.125,12.875);
        box("@lemon_cordial",3.875,3.875,4.375,12.125,11.25,12.625);
        for(double x:new double[]{4.5,8.75}){
            double y=x<8?7.5:8.5;
            MedievalCatalog.motif("yellow_wool","cask_lemon","north",x,y,4.25,x+3,y+3,4.375);
            box("lime_wool",x+.375,11.25,5.125,x+1.625,11.625,6.125);
            box("green_wool",x+1.5,11.25,6,x+2.25,11.75,7.25);
        }
        tap(4,5.25);
        box("@aged_brass",3.375,12.75,3.875,12.625,13.375,13.125);
        round(OAK,4,13.375,14);
        round(DARK,1,14,14.75);
    }
    private static void pane(double x,double z,double X,double Z){
        MedievalCatalog.motif("@lemon_glass","lemon_glass","north south east west",x,3.875,z,X,12.75,Z);
    }

    private static void seals(){
        // Wine and grape juice can sit side by side with only the tap ends visible.
        MedievalCatalog.art("cask_goblet",0x501b33,0xffcd65,
            ".++++++++++.",".#........#.",".#::::::::#.",".#+:::::::#.",
            ".#+:::::::#.","..#::::::#..","...######...",".....##.....",
            ".....##.....",".....##.....","....####....","..########..");
        MedievalCatalog.art("cask_honeycomb",0x653016,0xf8aa24,
            "....++++....","...+####+...","...+####+...","...+####+...",
            "....++++....",".+++....+++.","+###+..+###+","+###+..+###+",
            "+###+..+###+",".+++....+++.","..#......#..",".........#..");
        MedievalCatalog.art("cask_drop",0x124370,0x66dafa,
            ".....#.....","....###....","....###....","...#####...","..#######..",
            ".#########.","###@@######","##@@#######","##@########",
            "##@########",".##@######.","..#######..","....###....");
        MedievalCatalog.art("cask_milk",0x355268,0xfff9df,
            "...#####...","...#####...","....@@@....","....@@@....",
            "...@@@@@...","..@@@@@@@..",".#########.",".#++######.",
            ".#++######.",".#++######.",".#########.",".#########.");
        MedievalCatalog.art("cask_berries",0x56132a,0xff4b70,
            "..gg..g..gg..","...ggggggg...",".....ggg.....","..###...###..",
            ".#++##.#++##.",".#####.#####.",".####:.####:.","..###...###..",
            ".....###.....","....#++##....","....#####....","....####:....",".....###.....");
        MedievalCatalog.art("cask_lemon",0xf1ad15,0xffdd4b,
            "...@@@@@@...","..@###@##@..",".@@###@##@@.","@##@##@#@##@",
            "@###@#@@###@","@####@@####@","@@@@@@@@@@@@","@###@@#@###@",
            "@##@#@##@##@",".@@##@###@@.","..@##@###@..","...@@@@@@...");
    }
    private static void materials(){
        surface("whitewashed_staves",0xdbc9a7,true);
        surface("pewter",0x798696,false);
        surface("aged_brass",0xb77a2e,false);
        surface("apple_glaze",0x549046,false);
        surface("grape_glaze",0x61388e,false);
        surface("berry_glaze",0x972344,false);
        surface("lemon_cordial",0xfac324,false);
        var glass=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<16;y++)for(int x=0;x<16;x++){
            if(x==0||y==0||y==15||x==15)glass.setRGB(x,y,0xffa0d3d7);
            else if(x+y==6&&x<=4||x+y==9&&x<=3||x+y==24&&x>=12)glass.setRGB(x,y,0xffe3fcff);
        }
        save("lemon_glass",glass);
    }
    private static void surface(String id,int rgb,boolean wood){
        var image=new BufferedImage(32,32,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<32;y++)for(int x=0;x<32;x++){
            int shade=(x*31+y*29+x*y*5)%15-7;
            if(wood)shade+=switch(y%8){case 0->-50;case 1->14;case 7->-17;default->(x/6+y*3)%11-5;};
            else shade+=switch(x){case 7,23->23;case 8,24->45;case 5,6,9,10,21,22,25,26->9;default->-4;};
            int shaded=0;
            for(int shift:new int[]{0,8,16})shaded|=Math.clamp(((rgb>>shift)&255)+shade,0,255)<<shift;
            image.setRGB(x,y,shaded);
        }
        save(id,image);
    }
    private static void save(String id,BufferedImage image){
        var path=MedievalCatalog.output.resolve(MedievalCatalog.ROOT+"textures/block/"+id+".png");
        try{
            Files.createDirectories(path.getParent());
            ImageIO.write(image,"png",path.toFile());
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
}

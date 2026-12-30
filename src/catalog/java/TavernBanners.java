import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import javax.imageio.ImageIO;

/** House colours for the five tavern fronts. The projecting guild signs keep their shared mug. */
final class TavernBanners {
    private TavernBanners(){}

    // Each 26-square embroidery chart fits inside the same three-stitch border.
    // The cloth swatch also covers the folded sides and the six strips of the hem.
    static void generate(){
        make("alehouse_banner",0x891d30,0xe3a644,"yellow_wool",new int[]{2,1,0,0,1,2},"""
            ..........................
            ..y....wc..............y..
            ..g.......www..........g..
            y.g......wwwww..ww.....g.y
            gh..y..cwwwwwwwwwww..y..hg
            .g.gg.wwwwwwwwwwwwww.gg.g.
            y.hgywwwwwccwwwwwwcc.ygh.y
            gy.g.wwcwwccccwwcccu..g.yg
            .ghh.cucwcccccccuuu.c.hhg.
            ..g..uucwccuucuugggh...g..
            .ygh.htcctcthucuhhh...hgy.
            ..g...bccoooocuoggggg..g..
            ...h..buoppopcuobhhoo.h...
            ...h.hyggggggugggghbtbo...
            ....hboghhhoghhhgoo.tbo...
            ....hhbpoppoooobbh..tbo...
            .....hbpoppoooobbh..tbo...
            .....hbpoppoooobbh..tbo...
            .....hbpoppoooobbh..tbo...
            .....hbpoppoooobbhtbboh...
            .....hyggggggggggghoooh...
            .....boghhhoghgoooobbh....
            .....hygygggggggggh.......
            .....bhhhhhhhhhhbhh.......
            ......tttttttttttt........
            ..........................
            """);
        make("merchants_house_banner",0x532077,0xf7bf40,"yellow_wool",new int[]{0,1,2,2,1,0},"""
            ............yy............
            ...........yyyg...........
            ..........ywcggh..........
            ..........yggggy..........
            .....hyyyyggghggyyyyh.....
            ....yggghhbbghbbhhgggy....
            ...ygghb....gh....bhggy...
            ...gbgb.....gh.....bgbg...
            ....g.g.....gh.....g.g....
            ...g...g....gh....g...g...
            ...g...g....gh....g...g...
            ..g.....g...yg...g.....g..
            ..g.....g..gygh..g.....g..
            .g.......g..gh..g.......g.
            .g.......g..gh..g.......g.
            cyyyyyyyyyg.gh.gyyyyyyyyyc
            hggggggggh..gh..hggggggggh
            .hggggggh..yyyy..hggggggh.
            ..ohhhhh..yygggh..hhhhho..
            ....ttt..yggyyggh..ttt....
            .........ygghhggb.........
            .........hggggghb.........
            ..y.......hggghb.......y..
            .ygy.......bbbb.......ygy.
            ..h...yygggggggggggh...h..
            ......bbbbbbbbbbbbbb......
            """);
        make("stone_taproom_banner",0x354251,0xe58b53,"copper_block",new int[]{1,0,0,0,0,1},"""
            ..........................
            ..........yyyyyy..........
            .......sscyhggghcss.......
            .....scslddhgghddlscs.....
            ....sssldkkhghhkkdlsss....
            ...ssldkkkkkbbkkkkkdlss...
            ..csldkkkkkkkrkkkkkkdlsc..
            ..slddkkkkkkfrkkkkkkddls..
            ..ssslkkkkkkffrkkkkklsss..
            ..ssslkkkkkrforkkkkklsss..
            ..sssdkkkkrfoorkkkkkdsss..
            .ggggggkkkrfooorkkkgggggg.
            .hoooookrkrfooorkrkoooooh.
            ..ccsdkrfrfoohoorrkkdscc..
            ..ssldkrfffoogoofrkkdlss..
            ..llddkrffoogygoofrkddll..
            ..ddddkrfoogywygoorkdddd..
            ..ccsdkrfooywwwyoorkdscc..
            ..ssldkrfoygwwwgorfkdlss..
            ..llddkkrfoyccygofkkddll..
            ..ddddkkkrroggggrkkkdddd..
            ..ccsdkkkkkffrfkkkkkdscc..
            ..sssstohhhhhhoooootssss..
            .llllltbtttbbttttbbtlllll.
            oooooooooooooooooooooooooo
            bbbbbbbbbbbbbbbbbbbbbbbbbb
            """);
        make("games_hall_banner",0x153e92,0xc7d9ea,"iron_block",new int[]{1,0,2,2,0,1},"""
            ...ssss...................
            ..cccckksss...........s...
            .ccccccccccssl.......sws..
            wwwwccccccccsl........s...
            wwwwwwwwccccsl............
            wkkwwwwwwwwcsl............
            wkkwwwwkkwwcsl......sss...
            wwwwwwwkkwwcslsssssssccc..
            wwwwkkwwwwwcdssscddcccccc.
            wwwwkkwwwwwcdlcccccccccwww
            wkkwwwwwwwwcdlsccccwwwkkww
            wkkwwwwkkwwcdlswwwwwwwkkww
            wwwwwwwkkwwcdlswwwwwwwwwww
            ccccwwwwwwwcdddwwwwwwwwwww
            ....ccccwwwcdddwwwwkkwwwww
            ........cccddlswwwwkkwwwww
            ............dlswwwwwwwwwww
            ...s........dlswwwwwwwwwww
            ..sws.......dlswkkwwwwwwww
            ...s.........lswkkwwwwwccc
            ..............swwwwcccc...
            ...............cccc.......
            ..ss..ss..ss..ss..ss..ss..
            ..ss..ss..ss..ss..ss..ss..
            ss..ss..ss..ss..ss..ss..ss
            ss..ss..ss..ss..ss..ss..ss
            """);
        make("garden_tavern_banner",0x145238,0xffe0ab,"sandstone_top",new int[]{1,0,1,1,0,1},"""
            ............av............
            .....v......az......v.....
            ....av.....vmvv.....va....
            ...zagyyyyyyyyyyyyyygaz...
            ...zvhgggggggggggggghvz...
            ..vm..koyyyyyyyyyyoh..mv..
            .aP...orrrrrrrrrrrrh...Pa.
            .PPP..ogyyyyyyyyyghh..PPP.
            PPyPQ.oycgggggggghhh.PPyPQ
            .QPQ...gycgggggghhh...QPQ.
            ..Qa...gyygggggghhh...aQ..
            .v.a....oyygggghhh....a.v.
            .vz.a...oggggghhbb...a.zv.
            ..vav....hoooohhb....vav..
            ...vz.....hhgghh.....zv...
            ....P.......gh.......P....
            ...PPP.....yygb.....PPP...
            ..PPyPQ....gggh....PPyPQ..
            ...QPQav....gh....vaQPQ...
            ....Q..vvv..gh..vvv..Q....
            zva.zz...mvyygbvm...zz.azv
            vazv.mv..yygggghh..vm.avmm
            .mmv....yggggggghh...av...
            ...vvvz.hhhhhhhhhh..zm....
            ........mmz....zmm........
            ..........................
            """);
        MedievalCatalog.locale.put("block.crafttheages.merchants_house_banner","Merchant's House Banner");
    }

    private static void make(String id,int ground,int edging,String trim,int[] hem,String chart){
        String[] rows=chart.lines().toArray(String[]::new);
        if(rows.length!=26||chart.lines().anyMatch(row->row.length()!=26))
            throw new IllegalArgumentException("Invalid design for "+id);
        var face=new BufferedImage(64,64,BufferedImage.TYPE_INT_RGB);
        var cloth=new BufferedImage(64,64,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<64;y++)for(int x=0;x<64;x++){
            int col=x/2,row=y/2;
            int dx=Math.min(col,31-col),dy=Math.min(row,31-row);
            int ink=ground;
            if(dx>=3&&dy>=3)ink=thread(rows[row-3].charAt(col-3),ground);
            else if(dx==0||dy==0)ink=shade(ground,-17);
            else if(dx==1||dy==1)ink=edging;
            if(dx+dy==3)ink=0xffedb2;
            if(dx==2&&dy==2)ink=edging;
            int grain=(x*13+y*11+x*y*9)%13-6+((x+y)%2==0?4:-4);
            int fold=switch(col%8){case 0,7->-8;case 3,4->6;default->0;};
            face.setRGB(x,y,shade(ink,grain+fold));
            cloth.setRGB(x,y,shade(ground,grain+fold));
        }
        write(id,face);
        write(id+"_cloth",cloth);
        MedievalCatalog.banner(id,id,"@"+id+"_cloth",trim,hem);
        MedievalCatalog.finish();
    }

    private static int thread(char stitch,int ground){
        return switch(stitch){
            case '.'->ground; case 'k'->0x191526; case 't'->0x551f1b; case 'b'->0x863820;
            case 'h'->0xc87620; case 'g'->0xffbe37; case 'y'->0xffea83; case 'u'->0xd99964;
            case 'o'->0xe97137; case 'p'->0xffb57a; case 'r'->0xbb281f; case 'f'->0xff4922;
            case 'w'->0xfffaf0; case 'c'->0xffe0ad; case 's'->0xbecbda; case 'l'->0x8393a6;
            case 'd'->0x4b5469; case 'a'->0xc4e35b; case 'v'->0x88b64b; case 'z'->0x498635;
            case 'm'->0x255532; case 'P'->0xff98a3; case 'Q'->0xcb4575;
            default->throw new IllegalArgumentException("Unknown thread "+stitch);
        };
    }
    private static int shade(int color,int delta){
        int rgb=0;
        for(int shift=0;shift<=16;shift+=8)rgb|=Math.clamp(((color>>shift)&255)+delta,0,255)<<shift;
        return rgb;
    }
    private static void write(String name,BufferedImage image){
        var path=MedievalCatalog.output.resolve(MedievalCatalog.ROOT+"textures/block/"+name+".png");
        try{
            Files.createDirectories(path.getParent());
            ImageIO.write(image,"png",path.toFile());
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
}

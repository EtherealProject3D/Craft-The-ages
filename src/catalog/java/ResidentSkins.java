import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import javax.imageio.ImageIO;

/** Additional wide-arm skins. The original trade portraits remain variant zero. */
public final class ResidentSkins {
    // Visitor.CLOTHES draws from these trades for the much larger street population.
    private static final Set<String> STREET=Set.of("townhouse","manor","farmstead","carpenter","tailor",
        "bookshop","farmer","weaver","store","grocer");
    private static final Set<String> BEARDS=Set.of("smith","grocer","butcher","sexton","baker","guard",
        "carpenter","bookshop","warehouse","granary","fishery","sawmill","bounty","treasury","barracks");
    private static final int[] SKIN={0xd89968,0x914f35,0xf0b989,0xb57048,0xe0a679,0x784332,0xbf825a};
    private static final int[] HAIR={0x332226,0x904026,0x654022,0xc4914e,0x3b2921,0xada18f,0x241c22,0x783023};
    private static final int[] EYES={0x386352,0x714428,0x467692,0x624531,0x556530};
    private static final int[] DYES={0x446650,0x873b3a,0x2e526e,0x954e2f,0x5f4169,0x83632e,0x2a6162,0x6b334a};
    private static final int[] LINEN={0xf0dfc0,0xb6c4b9,0xdebb8c,0xede7d7,0xbc9c85};
    private static final String[] FRINGE={"43211234","22111122","53322115","41100014","32323233","51223335"};
    private static final int CLEAR=-1, BRASS=0xedb852;
    private enum Face { TOP, BOTTOM, RIGHT, FRONT, LEFT, BACK }
    private enum Hat { BARE, CAP, SCARF, BRAID, HOOD, HELM, WREATH, TOQUE }
    private enum Cut { VEST, MANTLE, SATCHEL, LACED, APRON, TABARD }
    private final BufferedImage image=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
    private final String job;
    private final int skin,hair,eyes,dye,linen,cloth,trim,leather,style;
    private final Hat hat;
    private final Cut cut;
    private final boolean beard;

    public static void main(String[] args) throws IOException {
        Path source=Path.of(args[0]), output=Files.createDirectories(Path.of(args[1]));
        if(Files.isSameFile(source,output))throw new IOException("Resident skin output must be separate");
        try(var files=Files.newDirectoryStream(source,"*.png")){
            for(Path file:files){
                String name=file.getFileName().toString().replaceFirst("\\.png$","");
                BufferedImage original=ImageIO.read(file.toFile());
                if(original==null||original.getWidth()!=64||original.getHeight()!=64)
                    throw new IOException("Expected a 64x64 skin at "+file);
                variants(output,original,name,1,STREET.contains(name)?15:3);
                if(name.equals("brewery"))variants(output,original,"tavern",0,3);
                if(name.equals("peddler"))variants(output,original,"musician",0,3);
                if(name.equals("innkeeper"))for(String job:new String[]{"cook","inn_server","dishwasher"})
                    variants(output,original,job,0,3);
            }
        }
    }
    private static void variants(Path out,BufferedImage original,String job,int first,int last) throws IOException {
        for(int i=first;i<=last;i++){
            var portrait=new ResidentSkins(original,job,i);
            String name=job+(i==0?"":"_"+i)+".png";
            ImageIO.write(portrait.image,"png",out.resolve(name).toFile());
        }
    }

    private ResidentSkins(BufferedImage original,String job,int i){
        this.job=job;
        int seed=Math.floorMod(job.hashCode(),997);
        style=seed+i;
        skin=SKIN[(seed+3*i)%SKIN.length];
        hair=HAIR[(seed/7+5*i)%HAIR.length];
        eyes=EYES[(seed/11+2*i)%EYES.length];
        dye=job.equals("dishwasher")?0x227070:DYES[(seed/3+3*i)%DYES.length];
        linen=switch(job){
            case "cook","inn_server" -> 0xfff9e9;
            case "dishwasher" -> 0x8bc2b8;
            default -> LINEN[(seed/5+i)%LINEN.length];
        };
        leather=style%2==0?0x593023:0x392529;
        // Sample the original jacket's side and hem. Keep trade colours on uniforms.
        int uniform=original.getRGB(18,40)&0xffffff;
        trim=switch(job){
            case "cook" -> 0x8c3430;
            case "inn_server" -> BRASS;
            case "dishwasher" -> 0xd5efe6;
            default -> original.getRGB(24,47)&0xffffff;
        };
        cloth=switch(job){
            case "tavern" -> style%2==0?0x682634:0x2b4d47;
            case "musician" -> 0x583368;
            case "cook" -> 0xf4f3ed;
            case "inn_server" -> 0x224b99;
            case "dishwasher" -> 0x1e5c65;
            default -> STREET.contains(job)&&i>3?dye:shade(uniform,(i%3-1)*15);
        };
        hat=switch(job){
            case "guard","barracks" -> Hat.HELM;
            case "bandit","highwayman","tracker","fugitive" -> Hat.HOOD;
            case "florist" -> Hat.WREATH;
            case "baker" -> Hat.CAP;
            case "cook" -> Hat.TOQUE;
            case "inn_server" -> style%2==0?Hat.BRAID:Hat.BARE;
            case "dishwasher" -> Hat.SCARF;
            default -> Hat.values()[(seed/5+i)%5];
        };
        cut=switch(job){
            case "smith","tannery","butcher","baker","brewery","innkeeper","tavern",
                 "cook","inn_server","dishwasher" -> Cut.APRON;
            case "guard","barracks","sexton","court" -> Cut.TABARD;
            case "peddler","tracker","musician" -> Cut.SATCHEL;
            default -> Cut.values()[(seed/7+i)%Cut.values().length];
        };
        beard=BEARDS.contains(job)&&style%3!=0;
        box(0,0,8,8,8,this::head);
        box(32,0,8,8,8,this::headwear);
        box(16,16,8,12,4,(f,x,y)->f==Face.FRONT&&y<2&&x>=2+y&&x<6-y?skin:linen);
        box(16,32,8,12,4,this::jacket);
        for(boolean left:new boolean[]{false,true})limbs(left);
    }

    private int head(Face f,int x,int y){
        if(f==Face.TOP||f==Face.BACK)return hair;
        if(f==Face.BOTTOM)return beard?hair:skin;
        if(f!=Face.FRONT){
            int depth=f==Face.LEFT?x:7-x;
            if(depth==3&&(y==4||y==5))return shade(skin,-12);
            return depth>2||y<3||beard&&y>=6?hair:skin;
        }
        if(y<FRINGE[style%FRINGE.length].charAt(x)-'0')return hair;
        if(y==3&&(x==1||x==2||x==5||x==6))return shade(hair,-9);
        if(y==4&&(x==1||x==6))return 0xfff1d8;
        if(y==4&&(x==2||x==5))return eyes;
        if(y==6&&(x==3||x==4))return style%2==0?0x8c4331:0x70332b;
        if(beard&&(y>=6||y==5&&(x==0||x==7||style%3==1)))return hair;
        if(y==5&&(x==3||x==4))return shade(skin,-17);
        if(y==5&&style%3==0&&(x==1||x==6))return shade(skin,-34);
        return skin;
    }

    private int headwear(Face f,int x,int y){
        if(f==Face.BOTTOM)return CLEAR;
        boolean top=f==Face.TOP, front=f==Face.FRONT;
        return switch(hat){
            case TOQUE -> top||y<2?x%3==1?0xe1e2dd:0xfffcf5:y==2?0xd3d0c8:CLEAR;
            case BARE -> !top&&y==0&&style%2==0?shade(hair,9):CLEAR;
            case BRAID -> !top&&(!front||x==0||x==7)?(y==6?trim:hair):CLEAR;
            case CAP -> top||y<2?job.equals("baker")?0xf0dfc8:dye:y==2?trim:CLEAR;
            case SCARF -> top||y<2||f==Face.BACK&&x<3?dye:front&&x==6&&y==2?BRASS:CLEAR;
            case HOOD -> top||!front||y<2||x==0||x==7?shade(cloth,-18):
                y>4&&(job.equals("bandit")||job.equals("highwayman"))?leather:CLEAR;
            case HELM -> top||y<2?0x77818b:y==2?trim:!front&&y<6?0x535965:CLEAR;
            case WREATH -> !top&&y==1?x%2==0?trim:0xf2d94a:CLEAR;
        };
    }

    private int jacket(Face f,int x,int y){
        if(f==Face.TOP||f==Face.BOTTOM)return CLEAR;
        boolean front=f==Face.FRONT;
        int edge=Math.min(x,7-x);
        if(job.equals("cook")){
            if(y==0||front&&y==1&&edge>=3)return trim;
            if(front&&edge==2&&y>=2&&y<=6&&y%2==0)return 0x36232a;
            if(y==8||front&&x==4&&y<8)return 0xd2d0c9;
            return cloth;
        }
        if(job.equals("inn_server")){
            if(y==0||y==7||y==11||front&&edge==1&&y<7)return BRASS;
            if(front&&((edge>=2&&y==1)||(edge==3&&y==2)||y>=8&&edge>0))return linen;
            if(front&&x==3&&y%2==0&&y<7)return BRASS;
            return cloth;
        }
        if(hat==Hat.BRAID&&f==Face.BACK&&edge==3&&y<6)return y==4?trim:hair;
        if(cut==Cut.MANTLE&&y<3)return front&&y==1&&x==2?BRASS:dye;
        if(cut==Cut.SATCHEL&&(front||f==Face.BACK)){
            int strap=front?x:7-x;
            if(strap==y||strap==y-1)return y==3?BRASS:leather;
            if(strap>=5&&y>=7&&y<=10)return y==8?0xa16234:leather;
        }
        if(y==7||y==8)return front&&edge==3?BRASS:leather;
        if(y==11)return trim;
        if(!front)return cloth;
        if(cut==Cut.APRON){
            if(y<3)return edge==1?cloth:CLEAR;
            if(edge==1&&y==3)return BRASS;
            if(edge>0)return switch(job){
                case "smith","tannery" -> y==6&&x>3?0x361f1a:0x784229;
                case "tavern","innkeeper" -> y>=9?0xf2dcc1:cloth;
                default -> linen;
            };
        }
        if(cut==Cut.TABARD){
            if(edge==1)return trim;
            if(y>=3&&y<=6&&edge>=(y==6?3:2))return BRASS;
        }
        if(cut==Cut.LACED&&edge==3&&y<7)return y<2?CLEAR:(x+y)%2==0?trim:leather;
        if(cut==Cut.VEST&&edge>=2&&y<7)return edge==2?trim:CLEAR;
        if(job.equals("musician")&&x>=4)return dye;
        if(edge>=2&&y<2)return CLEAR;
        return x==3&&y<7&&y%2==0?trim:cloth;
    }

    private void limbs(boolean left){
        int cuff=job.equals("dishwasher")?4:style%3==0?5:8;
        box(left?32:40,left?48:16,4,12,4,(f,x,y)->f==Face.BOTTOM||f!=Face.TOP&&y>cuff?skin:linen);
        box(left?48:40,left?48:32,4,12,4,(f,x,y)->{
            if(f==Face.TOP||f!=Face.BOTTOM&&y<2)return cut==Cut.MANTLE?dye:cloth;
            if(job.equals("smith")&&(f==Face.BOTTOM||y>8))return leather;
            if(f==Face.BOTTOM)return CLEAR;
            if(y==cuff||y==2)return trim;
            return style%2==0&&y<cuff?cloth:CLEAR;
        });
        int boot=style%2==0?7:9;
        box(left?16:0,left?48:16,4,12,4,(f,x,y)->{
            if(f==Face.BOTTOM||y==11)return 0x251c1f;
            if(y>=boot)return leather;
            return style%3==0?0x414150:0x594537;
        });
        box(0,left?48:32,4,12,4,(f,x,y)->{
            if(f==Face.TOP||f==Face.BOTTOM)return CLEAR;
            if(y==boot)return shade(leather,24);
            if(cut==Cut.APRON&&f==Face.FRONT&&y<4)
                return job.equals("smith")||job.equals("tannery")?0x784229:linen;
            if(cut==Cut.TABARD||cut==Cut.MANTLE)return y<5?cloth:y==5?trim:CLEAR;
            return CLEAR;
        });
    }

    // Same six unfolded faces and shaded edges as tools/residents.mjs.
    private interface Paint { int color(Face face,int x,int y); }
    private void box(int u,int v,int w,int h,int d,Paint paint){
        panel(u+d,v,w,d,Face.TOP,8,paint);
        panel(u+d+w,v,w,d,Face.BOTTOM,-18,paint);
        panel(u,v+d,d,h,Face.RIGHT,-9,paint);
        panel(u+d,v+d,w,h,Face.FRONT,0,paint);
        panel(u+d+w,v+d,d,h,Face.LEFT,-7,paint);
        panel(u+2*d+w,v+d,w,h,Face.BACK,-13,paint);
    }
    private void panel(int u,int v,int w,int h,Face face,int light,Paint paint){
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int color=paint.color(face,x,y);
            if(color==CLEAR)continue;
            int grain=((u+x)*41+(v+y)*13+(u+x)*(v+y)*17)%13-6;
            image.setRGB(u+x,v+y,0xff000000|shade(color,grain+light-(x==0?6:0)));
        }
    }
    private static int shade(int rgb,int amount){
        int color=0;
        for(int shift=0;shift<=16;shift+=8)
            color|=Math.clamp(((rgb>>shift)&255)+amount,0,255)<<shift;
        return color;
    }
}

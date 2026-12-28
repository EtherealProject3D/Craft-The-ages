package ages.town;

import java.util.*;

// All state belongs to one table. The caller owns seating, stakes and timeouts.
// Only a player's own dice or cards appear in their view.
final class TavernRules {
    private final Game game;
    TavernRules(String key,Random rng){
        game=switch(key){
            case "dice" -> new Dice(rng);
            case "hazard" -> new Hazard(rng);
            case "cards" -> new Cards(rng);
            case "checkers" -> new Checkers(rng);
            case "morris" -> new Morris(rng);
            case "chess" -> new Chess(rng);
            default -> throw new IllegalArgumentException("Unknown game "+key);
        };
    }
    // Only public pieces travel to the client. Private hands use the existing per-viewer text.
    String squares(){
        if(game instanceof Board b)return String.valueOf(b.board);
        if(game instanceof Morris m)return String.valueOf(m.board);
        return "";
    }
    int turn(){return game.side;}
    int outcome(){return game.result;}
    List<String> lines(int viewer){return List.copyOf(game.view(viewer));}
    List<String> moves(){return game.allowed();}
    void play(String move){game.play(move);}
    String bot(){return game.bot();}

    abstract static class Game {
        final Random rng;
        int side,result=-1;
        private List<String> legal;
        private final Map<String,Integer> seen=new HashMap<>();
        Game(Random random){rng=Objects.requireNonNull(random);}
        abstract List<String> view(int viewer);
        abstract List<String> choices();
        abstract void apply(String move);
        List<String> allowed(){
            if(result!=-1)return List.of();
            if(legal==null)legal=List.copyOf(choices());
            return legal;
        }
        void play(String move){
            if(move==null||!allowed().contains(move))throw new IllegalArgumentException("Illegal move");
            legal=null;
            apply(move);
        }
        String bot(){
            if(result!=-1)throw new IllegalStateException("Game finished");
            var options=allowed();
            return options.get(rng.nextInt(options.size()));
        }
        String best(java.util.function.ToIntFunction<String> score){
            int best=Integer.MIN_VALUE,ties=0;
            String choice=null;
            for(var m:allowed()){
                int value=score.applyAsInt(m);
                if(value>best){choice=m;best=value;ties=1;}
                else if(value==best&&rng.nextInt(++ties)==0)choice=m;
            }
            return Objects.requireNonNull(choice);
        }
        boolean third(String position){return seen.merge(side+position,1,Integer::sum)>=3;}
        int roll(){return 1+rng.nextInt(6);}
        String who(int player){return player==0?"P1":"P2";}
    }

    static final class Dice extends Game {
        final int[][] cups=new int[2][5];
        final int[] left={5,5};
        int count,face;
        String last="Each player starts with five dice.";
        Dice(Random rng){super(rng);shake();}
        private void shake(){
            count=face=0;
            for(int p=0;p<2;p++)for(int i=0;i<left[p];i++)cups[p][i]=roll();
        }
        private int matches(int p,int pip){
            int n=0;
            for(int i=0;i<left[p];i++)if(cups[p][i]==pip)n++;
            return n;
        }
        List<String> view(int p){
            return List.of(last,"P1 has "+left[0]+" dice. P2 has "+left[1]+".",
                p==0||p==1?"Your cup "+Arrays.toString(Arrays.copyOf(cups[p],left[p])):"Cups hidden",
                count==0?"Opening bid":who(1-side)+" bids "+count+" dice showing "+face+".",
                "Raise the quantity or the face at the same quantity.",
                "2x4 means at least two fours across both cups.",
                "No wild faces. Call a bluff to challenge the bid.",
                "The loser gives up a die. Last cup standing wins.");
        }
        private String bid(int n,int f){return n+"x"+f;}
        List<String> choices(){
            var out=new ArrayList<String>();
            if(count>0)out.add("call");
            for(int n=Math.max(1,count);n<=left[0]+left[1];n++)
                for(int f=n==count?face+1:1;f<=6;f++)out.add(bid(n,f));
            return out;
        }
        void apply(String move){
            if(move.equals("call")){
                int actual=matches(0,face)+matches(1,face);
                int loser=actual>=count?side:1-side;
                last="Bid "+bid(count,face)+", found "+actual+". "+who(loser)+" loses a die.";
                if(--left[loser]==0){result=1-loser;return;}
                side=loser;
                shake();
            }else{
                int x=move.indexOf('x');
                count=Integer.parseInt(move.substring(0,x));
                face=Integer.parseInt(move.substring(x+1));
                side=1-side;
            }
        }
        String bot(){
            // Only use this player's own cup and the size of the other cup.
            if(count>0&&count>matches(side,face)+left[1-side]/6.0+0.75+rng.nextDouble()*0.6)return "call";
            return best(m->{
                if(m.equals("call"))return -5;
                int f=m.charAt(m.length()-1)-'0';
                int n=Integer.parseInt(m.substring(0,m.indexOf('x')));
                return 10*(Math.min(n,matches(side,f))-n)-n+rng.nextInt(5);
            });
        }
    }

    // One caster, one banker. The main is declared before rolling the two dice.
    static final class Hazard extends Game {
        int main,chance;
        String last="P1 casts against P2, the banker.";
        Hazard(Random rng){super(rng);}
        List<String> view(int p){
            return List.of(last,main==0?"Choose a main from 5 through 9.":"Main "+main+(chance==0?"":" · Chance "+chance),
                "Win on the main. Opening 2 or 3 loses.",
                "Opening 11 wins only on main 7.",
                "Opening 12 wins only on main 6 or 8.",
                "Another total becomes your chance.",
                "Roll the chance again before the main to win.");
        }
        List<String> choices(){return main==0?List.of("5","6","7","8","9"):List.of("roll");}
        void apply(String move){
            if(main==0){main=Integer.parseInt(move);return;}
            int a=roll(),b=roll(),n=a+b;
            last="Rolled "+a+" + "+b+" = "+n;
            if(chance!=0){
                if(n==chance)result=0;
                else if(n==main)result=1;
            }else if(n==main)result=0;
            else if(n==2||n==3)result=1;
            else if(n==11)result=main==7?0:1;
            else if(n==12)result=main==6||main==8?0:1;
            else chance=n;
        }
    }

    static final class Cards extends Game {
        final List<Integer> deck=new ArrayList<>();
        final int[][] hands=new int[2][3];
        int discard,drawn=-1,knock=-1,turns;
        String last="Deal three, then draw and discard.";
        Cards(Random rng){
            super(rng);
            for(int i=0;i<52;i++)deck.add(i);
            Collections.shuffle(deck,rng);
            for(var hand:hands)for(int i=0;i<3;i++)hand[i]=deck.removeLast();
            discard=deck.removeLast();
        }
        static String card(int c){
            return "A23456789TJQK".substring(c%13,c%13+1)+"CDHS".charAt(c/13);
        }
        // Half-points let three of a kind score 30 1/2 without rounding.
        static int score(int[] hand){
            if(hand[0]%13==hand[1]%13&&hand[1]%13==hand[2]%13)return 61;
            int best=0;
            for(int c:hand){
                int n=0;
                for(int j:hand)if(c/13==j/13)n+=j%13==0?11:Math.min(10,j%13+1);
                best=Math.max(best,2*n);
            }
            return best;
        }
        private String hand(int p){
            var h=hands[p];
            int n=score(h);
            return card(h[0])+" "+card(h[1])+" "+card(h[2])+"  ("+(n==61?"30.5":Integer.toString(n/2))+")";
        }
        List<String> view(int p){
            var lines=new ArrayList<String>();
            lines.add(last);
            if(result!=-1){lines.add("P1  "+hand(0));lines.add("P2  "+hand(1));}
            else if(p==0||p==1)lines.add("Your hand  "+hand(p));
            if(drawn>=0)lines.add(p==side?"Drew "+card(drawn)+". Swap 1, 2, 3 or toss it.":"Choosing a discard.");
            else lines.add("Discard  "+card(discard)+" · Deck "+deck.size());
            lines.add("Draw blind or take the discard to replace 1, 2 or 3.");
            lines.add("Highest single suit wins. Ace 11, T/J/Q/K 10.");
            lines.add("Three of a kind is 30.5. 31 wins after a discard.");
            lines.add(knock<0?"Knock instead of drawing to give one last turn.":who(knock)+" knocked. One last turn.");
            return lines;
        }
        List<String> choices(){
            if(drawn>=0)return List.of("swap1","swap2","swap3","toss");
            return knock<0?List.of("draw","take1","take2","take3","knock"):List.of("draw","take1","take2","take3");
        }
        private void finish(){
            int a=score(hands[0]),b=score(hands[1]);
            result=a>b?0:b>a?1:2;
        }
        void apply(String move){
            if(move.equals("draw")){drawn=deck.removeLast();return;}
            if(move.equals("knock")){
                knock=side;
                last=who(side)+" knocked.";
            }else{
                if(move.equals("toss"))discard=drawn;
                else{
                    int index=move.charAt(4)-'1';
                    int incoming=drawn>=0?drawn:discard;
                    discard=hands[side][index];
                    hands[side][index]=incoming;
                }
                drawn=-1;
                last=who(side)+" discarded "+card(discard)+".";
                if(score(hands[side])==62||knock>=0||deck.isEmpty()||++turns>=80){finish();return;}
            }
            side=1-side;
        }
        String bot(){
            int n=score(hands[side]),best=n,slot=-1;
            var h=hands[side].clone();
            for(int i=0;i<3;i++){
                h[i]=drawn>=0?drawn:discard;
                int v=score(h);
                if(v>best){best=v;slot=i;}
                h[i]=hands[side][i];
            }
            if(slot>=0)return (drawn>=0?"swap":"take")+(slot+1);
            if(drawn>=0)return "toss";
            return knock<0&&n>=52?"knock":"draw";
        }
    }

    static final class Morris extends Game {
        static final List<String> POINTS=List.of("a1","d1","g1","b2","d2","f2","c3","d3","e3",
            "a4","b4","c4","e4","f4","g4","c5","d5","e5","b6","d6","f6","a7","d7","g7");
        static final int[][] LINES={{0,1,2},{3,4,5},{6,7,8},{9,10,11},{12,13,14},{15,16,17},{18,19,20},{21,22,23},
            {0,9,21},{3,10,18},{6,11,15},{1,4,7},{16,19,22},{8,12,17},{5,13,20},{2,14,23}};
        final char[] board=new char[24];
        int placed,quiet;
        boolean remove;
        Morris(Random rng){super(rng);Arrays.fill(board,'.');}
        private char stone(int p){return p==0?'X':'O';}
        private int count(int p){
            int n=0;
            for(char c:board)if(c==stone(p))n++;
            return n;
        }
        private boolean mill(int i){
            for(var l:LINES)if((l[0]==i||l[1]==i||l[2]==i)&&board[l[0]]==board[l[1]]&&board[l[0]]==board[l[2]])return true;
            return false;
        }
        private boolean adjacent(int i,int j){
            for(var l:LINES)if(l[1]==i&&(l[0]==j||l[2]==j)||l[1]==j&&(l[0]==i||l[2]==i))return true;
            return false;
        }
        List<String> view(int p){
            var out=new ArrayList<String>();
            out.add("P1 X · P2 O     A B C D E F G");
            for(int rank=7;rank>=1;rank--){
                var line=new StringBuilder(rank+"    ");
                for(char file='a';file<='g';file++){
                    int i=POINTS.indexOf(""+file+rank);
                    line.append(i<0?"   ":board[i]=='.'?"+  ":board[i]+"  ");
                }
                out.add(line.toString());
            }
            out.add(remove?"Mill! Take an opposing stone.":placed<18?"Place on + ("+(18-placed)+" left). Line up three.":
                count(side)==3?"Three left. Fly to any open point.":"Slide one space along a line to form a mill.");
            out.add("No diagonal or center crossing. Win by trapping or reducing to two.");
            return out;
        }
        List<String> choices(){
            var out=new ArrayList<String>();
            if(remove){
                var protectedStones=new ArrayList<String>();
                for(int i=0;i<24;i++)if(board[i]==stone(1-side))
                    (mill(i)?protectedStones:out).add("take"+POINTS.get(i));
                return out.isEmpty()?protectedStones:out;
            }
            boolean fly=count(side)==3;
            for(int i=0;i<24;i++)if(board[i]=='.'){
                if(placed<18)out.add(POINTS.get(i));
                else for(int j=0;j<24;j++)if(board[j]==stone(side)&&(fly||adjacent(j,i)))out.add(POINTS.get(j)+POINTS.get(i));
            }
            return out;
        }
        void apply(String move){
            int to=POINTS.indexOf(move.substring(move.length()-2));
            if(remove){
                board[to]='.';
                quiet=0;
                remove=false;
            }else{
                if(placed<18)placed++;
                else{board[POINTS.indexOf(move.substring(0,2))]='.';quiet++;}
                board[to]=stone(side);
                if(mill(to)&&count(1-side)>0){remove=true;return;}
            }
            side=1-side;
            if(placed==18){
                if(count(side)<3||choices().isEmpty())result=1-side;
                else if(quiet>=100||third(String.valueOf(board)))result=2;
            }
        }
        String bot(){
            if(remove)return super.bot();
            return best(m->{
                int to=POINTS.indexOf(m.substring(m.length()-2));
                int from=m.length()==4?POINTS.indexOf(m.substring(0,2)):-1;
                if(from>=0)board[from]='.';
                board[to]=stone(1-side);
                int score=mill(to)?3:0;
                board[to]=stone(side);
                if(mill(to))score+=5;
                board[to]='.';
                if(from>=0)board[from]=stone(side);
                return score;
            });
        }
    }

    abstract static class Board extends Game {
        final char[] board=new char[64];
        String last="";
        Board(Random rng){super(rng);Arrays.fill(board,'.');}
        static String square(int n){return ""+(char)('a'+n%8)+(char)('1'+n/8);}
        static int at(String m,int i){return m.charAt(i)-'a'+8*(m.charAt(i+1)-'1');}
        static boolean valid(int x,int y){return x>=0&&x<8&&y>=0&&y<8;}
        static boolean owns(char piece,int p){return piece!='.'&&Character.isUpperCase(piece)==(p==0);}
        abstract String hint();
        List<String> view(int p){
            var out=new ArrayList<String>();
            out.add("P1 capitals · P2 lowercase   "+last);
            for(int row=7;row>=0;row--){
                var line=new StringBuilder((row+1)+"   ");
                for(int col=0;col<8;col++){
                    char c=board[row*8+col];
                    line.append(c=='.'?"-":Character.toString(c)).append(' ');
                }
                out.add(line.toString());
            }
            out.add("     a b c d e f g h    "+hint());
            return out;
        }
    }

    static final class Checkers extends Board {
        int chain=-1,quiet;
        Checkers(Random rng){
            super(rng);
            for(int i=0;i<64;i++)if((i/8+i%8)%2==0)board[i]=i<24?'M':i>=40?'m':'.';
        }
        String hint(){return chain>=0?"Keep jumping.":"M man · K king · jumps required";}
        List<String> choices(){
            var moves=new ArrayList<String>();
            var jumps=new ArrayList<String>();
            for(int i=0;i<64;i++)if((chain<0||chain==i)&&owns(board[i],side)){
                for(int dx:new int[]{-1,1})for(int dy:new int[]{-1,1}){
                    if(Character.toUpperCase(board[i])!='K'&&dy!=(side==0?1:-1))continue;
                    int x=i%8+dx,y=i/8+dy;
                    if(!valid(x,y))continue;
                    int j=y*8+x;
                    if(board[j]=='.')moves.add(square(i)+square(j));
                    else if(owns(board[j],1-side)&&valid(x+dx,y+dy)&&board[j+dx+8*dy]=='.')
                        jumps.add(square(i)+square(j+dx+8*dy));
                }
            }
            return chain<0&&jumps.isEmpty()?moves:jumps;
        }
        void apply(String move){
            int i=at(move,0),j=at(move,2);
            boolean jump=Math.abs(i%8-j%8)==2;
            boolean man=Character.toUpperCase(board[i])=='M',crown=man&&(j<8||j>=56);
            quiet=man||jump?0:quiet+1;
            board[j]=crown?(side==0?'K':'k'):board[i];
            board[i]='.';
            last=move;
            if(jump){
                board[(i+j)/2]='.';
                chain=j;
                if(!crown&&!choices().isEmpty())return;
            }
            chain=-1;
            side=1-side;
            if(choices().isEmpty())result=1-side;
            else if(quiet>=80||third(String.valueOf(board)))result=2;
        }
        String bot(){
            return best(m->{
                int i=at(m,0),j=at(m,2);
                return Character.toUpperCase(board[i])=='K'?0:(j<8||j>=56?4:1);
            });
        }
    }

    static final class Chess extends Board {
        static final int[][] RAYS={{0,1},{1,0},{0,-1},{-1,0},{1,1},{1,-1},{-1,1},{-1,-1}};
        static final int[][] KNIGHTS={{1,2},{2,1},{-1,2},{-2,1},{-2,-1},{-1,-2},{2,-1},{1,-2}};
        int castles=15,ep=-1,quiet;
        Chess(Random rng){
            super(rng);
            "RNBQKBNRPPPPPPPP".getChars(0,16,board,0);
            "pppppppprnbqkbnr".getChars(0,16,board,48);
            third(position());
        }
        String hint(){return check(board,side)?"Check":"King two spaces to castle.";}
        private static boolean attack(char[] b,int target,int enemy){
            int x=target%8,y=target/8;
            for(var a:KNIGHTS)if(valid(x+a[0],y+a[1])&&b[target+a[0]+8*a[1]]==(enemy==0?'N':'n'))return true;
            for(int i=0;i<RAYS.length;i++){
                int dx=RAYS[i][0],dy=RAYS[i][1];
                for(int n=1;valid(x+n*dx,y+n*dy);n++){
                    char c=b[target+n*(dx+8*dy)];
                    if(c=='.')continue;
                    if(owns(c,enemy)){
                        char piece=Character.toUpperCase(c);
                        if(piece=='Q'||(i<4?piece=='R':piece=='B'))return true;
                        if(n==1&&(piece=='K'||piece=='P'&&i>=4&&dy==(enemy==0?-1:1)))return true;
                    }
                    break;
                }
            }
            return false;
        }
        private static boolean check(char[] b,int p){
            char king=p==0?'K':'k';
            for(int i=0;i<64;i++)if(b[i]==king)return attack(b,i,1-p);
            throw new IllegalStateException("Missing king");
        }
        private static void move(char[] b,int i,int j,char promotion){
            char c=b[i];
            if(Character.toUpperCase(c)=='P'&&b[j]=='.'&&i%8!=j%8)b[i/8*8+j%8]='.';
            if(Character.toUpperCase(c)=='K'&&Math.abs(i-j)==2){
                int rook=i<j?i+3:i-4;
                b[(i+j)/2]=b[rook];
                b[rook]='.';
            }
            b[i]='.';
            b[j]=promotion==0?c:Character.isUpperCase(c)?Character.toUpperCase(promotion):promotion;
        }
        private void add(List<String> moves,int i,int j){
            if(owns(board[j],side)||Character.toUpperCase(board[j])=='K')return;
            var test=board.clone();
            move(test,i,j,(char)0);
            if(check(test,side))return;
            String m=square(i)+square(j);
            if(Character.toUpperCase(board[i])=='P'&&(j<8||j>=56))
                for(char c:"qrbn".toCharArray())moves.add(m+c);
            else moves.add(m);
        }
        private void pawn(List<String> moves,int i){
            int dy=side==0?1:-1,y=i/8,x=i%8;
            if(!valid(x,y+dy))return;
            int j=i+8*dy;
            if(board[j]=='.'){
                add(moves,i,j);
                if(y==(side==0?1:6)&&board[j+8*dy]=='.')add(moves,i,j+8*dy);
            }
            for(int dx:new int[]{-1,1})if(valid(x+dx,y+dy)&&(owns(board[j+dx],1-side)||ep==j+dx))add(moves,i,j+dx);
        }
        private void castle(List<String> moves,int i){
            if(i!=(side==0?4:60)||check(board,side))return;
            for(int dx:new int[]{-1,1}){
                int rook=i+(dx==1?3:-4);
                if((castles&right(rook))==0||board[rook]!=(side==0?'R':'r'))continue;
                if(board[i+dx]!='.'||board[i+2*dx]!='.'||dx<0&&board[i-3]!='.')continue;
                if(!attack(board,i+dx,1-side))add(moves,i,i+2*dx);
            }
        }
        List<String> choices(){
            var moves=new ArrayList<String>();
            for(int i=0;i<64;i++)if(owns(board[i],side)){
                char c=Character.toUpperCase(board[i]);
                if(c=='P'){pawn(moves,i);continue;}
                if(c=='K')castle(moves,i);
                var dirs=c=='N'?KNIGHTS:RAYS;
                for(int d=0;d<dirs.length;d++){
                    if(c=='R'&&d>=4||c=='B'&&d<4)continue;
                    int dx=dirs[d][0],dy=dirs[d][1];
                    for(int n=1;valid(i%8+n*dx,i/8+n*dy);n++){
                        int j=i+n*(dx+8*dy);
                        add(moves,i,j);
                        if(board[j]!='.'||c=='K'||c=='N')break;
                    }
                }
            }
            return moves;
        }
        private int right(int square){
            return switch(square){case 0->1;case 7->2;case 56->4;case 63->8;case 4->3;case 60->12;default->0;};
        }
        private boolean material(){
            int minors=0;
            boolean knight=false;
            int bishops=0;
            for(int i=0;i<64;i++)switch(Character.toUpperCase(board[i])){
                case 'P','R','Q' -> {return true;}
                case 'N' -> {knight=true;minors++;}
                case 'B' -> {bishops|=1<<((i%8+i/8)%2);minors++;}
            }
            return minors>=2&&(knight||bishops==3);
        }
        private String position(){
            int target=-1;
            if(ep>=0)for(String m:allowed())if(at(m,2)==ep&&Character.toUpperCase(board[at(m,0)])=='P')target=ep;
            return String.valueOf(board)+":"+castles+":"+target;
        }
        void apply(String m){
            int i=at(m,0),j=at(m,2);
            boolean pawn=Character.toUpperCase(board[i])=='P';
            quiet=pawn||board[j]!='.'?0:quiet+1;
            castles&=~(right(i)|right(j));
            ep=pawn&&Math.abs(i-j)==16?(i+j)/2:-1;
            move(board,i,j,m.length()==5?m.charAt(4):0);
            last=m;
            side=1-side;
            if(allowed().isEmpty())result=check(board,side)?1-side:2;
            else if(quiet>=100||!material()||third(position()))result=2;
        }
        private static int worth(char c){
            return switch(Character.toUpperCase(c)){case 'P'->1;case 'B','N'->3;case 'R'->5;case 'Q'->9;default->0;};
        }
        String bot(){
            return best(m->{
                int i=at(m,0),j=at(m,2);
                var temp=board.clone();
                move(temp,i,j,m.length()==5?m.charAt(4):0);
                int gain=worth(board[j])+(m.length()==5?worth(temp[j])-1:0);
                if(attack(temp,j,1-side))gain-=worth(temp[j]);
                return gain*8+(check(temp,1-side)?3:0)+(j%8>=2&&j%8<=5&&j/8>=2&&j/8<=5?2:0)+rng.nextInt(5);
            });
        }
    }
}

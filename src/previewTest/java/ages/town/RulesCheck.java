package ages.town;

import java.util.*;

final class RulesCheck {
    private static void check(boolean pass,String label){
        if(!pass)throw new AssertionError("TAVERN "+label);
    }
    private static TavernRules game(String key){return new TavernRules(key,new Random(137));}
    private static TavernRules sequence(String key,String... moves){
        var g=game(key);
        for(String m:moves){check(g.moves().contains(m),key+" missing "+m);g.play(m);}
        return g;
    }
    private static void boards(){
        var c=game("chess");
        check(c.moves().size()==20,"chess opening");
        try{c.play("e1e8");throw new AssertionError("illegal move accepted");}
        catch(IllegalArgumentException expected){check(c.turn()==0&&c.moves().size()==20,"atomic rejection");}
        check(sequence("chess","f2f3","e7e5","g2g4","d8h4").outcome()==1,"checkmate");
        check(sequence("chess","e2e4","a7a5","e4e5","f7f5").moves().contains("e5f6"),"en passant");
        check(sequence("chess","e2e4","e7e5","g1f3","g8f6","f1e2","f8e7").moves().contains("e1g1"),"castling");
        check(sequence("chess","b1c3","g8f6","c3b1","f6g8","b1c3","g8f6","c3b1","f6g8").outcome()==2,"repetition");
        check(game("checkers").moves().size()==7,"checkers opening");
        var draughts=new TavernRules.Checkers(new Random(1));
        Arrays.fill(draughts.board,'.');
        draughts.board[0]='M';draughts.board[9]=draughts.board[27]='m';
        draughts.play("a1c3");
        check(draughts.side==0&&draughts.allowed().equals(List.of("c3e5")),"chain jump");
        draughts.play("c3e5");
        check(draughts.result==0,"last capture");
        var m=sequence("morris","a1","a4","d1","b4","g1");
        check(m.turn()==0&&m.moves().equals(List.of("takea4","takeb4")),"mill capture");
        m.play("takea4");
        check(m.turn()==1&&m.moves().contains("a4"),"continue placing");
    }
    private static void hidden(){
        var d=game("dice");
        check(d.moves().size()==60&&!d.moves().contains("call"),"first bid");
        check(d.lines(-1).stream().noneMatch(s->s.contains("[")),"private cups");
        d.play("10x6");
        check(d.moves().equals(List.of("call")),"maximum bid");
        d.play("call");
        check(d.moves().size()==54,"lost die");
        var h=game("hazard");
        check(h.moves().equals(List.of("5","6","7","8","9")),"hazard mains");
        h.play("7");
        check(h.moves().equals(List.of("roll")),"hazard roll");
        check(TavernRules.Cards.score(new int[]{0,9,10})==62,"31");
        check(TavernRules.Cards.score(new int[]{2,15,28})==61,"three of a kind");
        var cards=game("cards");
        var hidden=cards.lines(1);
        cards.play("draw");
        check(cards.turn()==0&&cards.lines(1).get(1).equals(hidden.get(1))&&cards.lines(1).stream().noneMatch(s->s.contains("Drew")),"draw privacy");
        cards.play("toss");
        cards.play("knock");
        check(!cards.moves().contains("knock"),"final turn");
        cards.play("take1");
        check(cards.outcome()>=0,"showdown");
    }
    static void run(){
        boards();
        hidden();
        for(var name:List.of("dice","hazard","cards","checkers","morris","chess")){
            for(int seed=0;seed<10;seed++){
                var g=new TavernRules(name,new Random(seed));
                for(int i=0;i<1000&&g.outcome()==-1;i++){
                    var moves=g.moves();
                    check(!moves.isEmpty()&&new HashSet<>(moves).size()==moves.size(),name+" legal moves");
                    check(g.lines(g.turn()).size()<=10,name+" view");
                    var m=g.bot();
                    check(moves.contains(m)&&m.matches("[a-z0-9]+"),name+" bot");
                    g.play(m);
                }
                check(g.outcome()>=0&&g.outcome()<=2&&g.moves().isEmpty(),name+" finished "+seed);
            }
        }
        System.out.println("TAVERN six rulesets, hidden information, 60 complete bot matches OK");
    }
}

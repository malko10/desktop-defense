package desktopdefense.rendering;

import desktopdefense.core.Upgrade;
import desktopdefense.core.SkillPath;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Map;
import static java.util.Map.entry;

/** Original pixel sprites. Dot cells are transparent. */
final class Sprites {
    private static final Map<Character, Color> PALETTE = Map.ofEntries(
            entry('#', new Color(0x212b40)), entry('s', new Color(0x52637c)),
            entry('v', new Color(0x8196a3)), entry('m', new Color(0x71d8c1)),
            entry('w', new Color(0xeaf4dc)), entry('p', new Color(0xeea281)),
            entry('o', new Color(0xc56665)), entry('y', new Color(0xffce81)),
            entry('t', new Color(0x398b91)), entry('b', new Color(0x34445e)),
            entry('h', new Color(0x77465c)), entry('r', new Color(0xae6672)),
            entry('l', new Color(0xbc9edb)), entry('a', new Color(0xf18a52)),
            entry('u', new Color(0x705b88)), entry('c', new Color(0xfff4be)),
            entry('f', new Color(0xf74c87)), entry('i', new Color(0xffacc3)),
            entry('g', new Color(0x66734a)), entry('k', new Color(0x394737)),
            entry('d', new Color(0xa3aa68)), entry('e', new Color(0x4cf5ff)));

    static final BufferedImage HEAVY_LASER = sprite(
            "..................######",
            "................##vewess##",
            ".##########....#vsbbwbsbv#################",
            "#meeeemtvv######vwb##vvvtmmmmmmmmmmmeewwvv#",
            "#mt####ssvvvvvvsvs##vvvv####vvvvvvvvvvvsvs#",
            "#m##...#########s##svsssvvvvwwwwwwwwwwvvvs#",
            "#t#.........##ss##.##sssb################s#",
            ".#s##.......#ss##....#mm#vtmetmetmetmetms#",
            ".#sv##......#vs#.....#tt#sttsttsttsttsttb#",
            ".#######....#ss#......###################",
            "............###");

    // The aircraft faces left, entering from the core on the right of the battlefield.
    static final BufferedImage SUPPORT_PLANE = sprite(
            "........#########################",
            ".......#dddddddddddddddddddddddg#",
            "........#ggdggggggggooggggggggk#",
            ".........######################",
            "............#v#.....#v#...............##",
            "............#s#.....#s#..............#dg#",
            "..........###s#####.###.............#ddg#",
            "........##mmwwvs##k#..#............#dggg#",
            "....####svvsvvv#gdgg###########...#dgggk#",
            "..##dddgggggggggggggggddddddddd###dggggk#",
            ".#vddgggggkdgdddgggggggggooggddddggggkk###",
            ".#svgggggkkgggggggkkkkkkkooggkkkkkkkkggddg#",
            "..##kkkkkkkggggggkkk######################",
            "....###kk###gdddggggggggggg##",
            ".......##...##ggggggggggggk#",
            "..............#############");

    static final BufferedImage SUPPORT_BOMB = sprite(
            ".#...#.", ".#####.", "..#s#..", ".#ggs#.", "#yddgs#", "#aayyg#", ".#vvk#.", "..###..");

    static final BufferedImage PULSE_CANNON = sprite(
            ".....###........###...",
            "....#vvs#...##.#vww#..",
            "..###bsb####vs##svv##.",
            ".#vvvssvsbbbssbbsvsvv#",
            "#vwwvs#bsvvrfrvrbsbsv#",
            "#vsssb#bsuuiuiuu#ssif#",
            "#sbbbs#bshhfhrhh#bsif#",
            ".#sbbs#bsbbbsbbb#sssv#",
            "..#bbss##bbbsbbb#sbss#",
            "...#ss#..###ss###bs##.",
            "....##......##...##...");
    static final BufferedImage PULSE_BOLT = sprite(
            ".......####.....",
            "....##hffir##...",
            "..#hffiiiccii#..",
            "hfffiiicccwccif#",
            "..#hffiiiccii#..",
            "....##hffir##...",
            ".......####.....");
    static final BufferedImage PULSE_FLASH = sprite(
            "..f............",
            "...if....f.....",
            "....ic..i......",
            "ff...iccc..ff..",
            ".ifiiicccii....",
            "fiiicwwwccciiif",
            ".ficccwccii....",
            "ff..iicc...f...",
            "...ii..ci......",
            "..f.....if.....");

    static final BufferedImage GUN = sprite(
            ".....##..##..",
            "####yyy##vv##",
            "vwwwvvssvsbb#",
            "#aasbbbb##pp#",
            ".###..#s#pp#.",
            "......###pp#.");
    static final BufferedImage SWORD = sprite(
            ".........#..",
            "........#y#.",
            "......#y##..",
            ".....#yy#...",
            ".....#w#y#..",
            "....#wm#....",
            "...#wm#.....",
            "..#wm#......",
            ".#wm#.......",
            "..#m#.......",
            ".##.........");
    static final BufferedImage ROUND = sprite(
            ".......#####...",
            "...##hhaayyy##.",
            ".hhraaaycccwwy#",
            "...##hhaayyy##.",
            ".......#####...");
    static final BufferedImage TROPHY = sprite(
            "....########....",
            ".###yccyyyyy###.",
            "#ycyyyyyyayyacy#",
            "#y#yycyaaayy#ay#",
            ".#y#yccyyay#ay#.",
            "..##yyyaaay###..",
            "....#yyaay#.....",
            ".....#yyaa#.....",
            "......#yy#......",
            "......#ya#......",
            "....##yyyy##....",
            "...#ccyyyyay#...",
            "...##########...");
    static final BufferedImage HEART_BREAK = sprite(
            "..####...####..",
            ".#yppo#.#oooo#.",
            "#yppooh#hooooh#",
            "#ppooh#..#oohh#",
            "#oooh#..#ohhhh#",
            ".#oooh#..#hhh#.",
            "..#oh#..#hhh#..",
            "...#hh#.#hh#...",
            "....#h#.#h#....",
            ".....##.##.....");
    static final BufferedImage BROKEN = sprite(
            ".......##.......",
            "......#pp#......",
            ".....#ppo#......",
            "....#ppoo#.#....",
            "...#ppoo#.#o#...",
            "..#ppooo##ooh#..",
            ".#ppooo#..#ohh#.",
            "#pooo##..#oohhh#",
            ".#oooh#..#ohhh#.",
            "..#oohh##ohhh#..",
            "...#ooh#ohhh#...",
            "....#oh#.hh#....",
            ".....#h#..#.....",
            "......##........");
    static final BufferedImage FOLDER = sprite(
            "...########...................",
            "..#ccyyyyyy##.................",
            "..#cyyyyyyyyy###############..",
            "..#yyyyyyyyyyppppppppppppppp#.",
            "..#p######################yp#.",
            ".##svvccccccccccccccccccvv###.",
            "#wssvyyyyyyyyyyyyyyyyyyyvssvw#",
            "#v#bvyyyyyyyyyyyyyyyyyyyvb#sv#",
            "#ssbypyyy############yyypybss#",
            ".#byypyy#bsssbbbbsssb#yypyyp#.",
            ".#pyypyy#bwoo#bb#oowb#yypyyp#.",
            ".#pyypyyy##oo#bb#oo##yyypyyp#.",
            ".#pyypyyyyy###ss###yyyyypyyp#.",
            ".#pyypyyyyyyy#cc#yyyyyyypyyp#.",
            ".#svbpypyyyyy#yy#yyyyypypbvs#.",
            ".#wsvbpppppppp##ppppppppbvsw#.",
            "..#ssvbbbbbbssvvssbbbbbbvss#..",
            "...########################...");
    static final BufferedImage FILE = sprite(
            "...########.....",
            "..#wwwwwwss#....",
            "..#wwwwwwsvs#...",
            "..#wwwwwwswws#..",
            "..#wwwwww#####..",
            "..#wwwppppppp#..",
            "..#ww#pppp#pp#..",
            "..#wp##pp##pp#..",
            "..#wwpppppppp#..",
            "..#wwww#wwwwv#..",
            "..#wwwwwwwwwv#..",
            "...##########...");
    static final BufferedImage CORE = sprite(
            ".......##.......",
            "......#ww#......",
            ".....#wwmm#.....",
            "....#wwmmmm#....",
            "...#wwmmmvmm#...",
            "..#wwmmmvvsmm#..",
            ".#wwmmmvvvssmm#.",
            "#wwmmmvvvvsssmm#",
            "#mmmmmvvvssssmm#",
            ".#mmmmmvvsssms#.",
            "..#mmmmmvsmmm#..",
            "...#mmmmmmsm#...",
            "....#mmmmss#....",
            ".....#mmss#.....",
            "......#ss#......",
            ".......##.......");
    private static final BufferedImage MAGAZINE = sprite(
            "...#####...", "..#ycycy#..", "..#yyyyy#..", "..#vvvvv#..", "..#swwss#..",
            "..#svvss#..", "..#sbbss#..", "..#svvss#..", ".##sbbss#..", ".#vvvvvv#..", "..######...");
    private static final BufferedImage RATE = sprite(
            "......###..",
            ".....#cy#..",
            "....#cy#...",
            "...#cy#....",
            "..#cyyyy##.",
            ".#cccyyy#..",
            ".####yy#...",
            "....#y#....",
            "...#y#.....",
            "..#y#......",
            "..##.......");
    private static final BufferedImage VITALITY = sprite(
            "...........",
            ".###..###..",
            "#ypo##opp#.",
            "#pppooppp#.",
            "#ppooppop#.",
            ".#pooopoo#.",
            "..#ooooo#..",
            "...#ooh#...",
            "....#h#....",
            ".....#.....",
            "...........");
    private static final BufferedImage SPEED = sprite(
            ".....####..",
            ".....#sv#..",
            ".tt..#mv#..",
            "...tm#ss#..",
            ".mm..#ss##.",
            "....#mmvs#.",
            "...#wmmvs#.",
            ".##wwmss##.",
            "#wwwwsss#..",
            "#########..",
            "...........");
    private static final BufferedImage JUMP = sprite(
            ".........##",
            ".......##w#",
            ".....##wmm#",
            "...##wwmm#.",
            "..#wwmmm#..",
            ".#wmmm##...",
            "#wmmm#vv#..",
            "#mm##vv#...",
            ".#m#vv#....",
            "..####.....",
            "...........");
    private static final BufferedImage ARMOR = sprite(
            ".....#.....",
            "..###w###..",
            ".#wwwmmtm#.",
            ".#wmmmttt#.",
            ".#wmmmttt#.",
            ".#wmmmttt#.",
            "..#mmmtt#..",
            "..#mmttt#..",
            "...#mtt#...",
            "....#t#....",
            ".....#.....");
    private static final BufferedImage REPAIR = sprite(
            ".......#..#",
            "......#v#.v",
            "......#svv#",
            "......#svs#",
            ".....#wss#.",
            "....#wvs#..",
            "...#wvs#...",
            "..#wvs#....",
            ".#wvs#.....",
            "#svs#......",
            ".###.......");

    private static final BufferedImage FLAME = sprite(
            ".....a.....","....aa.....","...aya..a..","..ayya.aa..","..ayyyyaa..",
            ".ayyyyyaa..",".ayyccyyya.",".ayccccyya.","..ayccyya..","...ayyya...","....aaa....");
    private static final BufferedImage PRISM = sprite(
            ".......wmm.","......wmmm.",".....wmmt..","....wmmt...","...wmmt....",
            "..lwmt.....",".lllu......","lllu.......",".lu........","u..........","...........");
    private static final BufferedImage MISSILE = sprite(
            ".......aaa.","......awwa.",".....wvwwa.","...##wvva..","..hhsvva...",
            ".hhhsvv....","..#hhhy....","..yyhyy....",".yca..y....","aca........","aa.........");

    static BufferedImage skill(SkillPath path) {
        return switch (path) {
            case FIRE -> FLAME;
            case STORM -> RATE;
            case LASER -> PRISM;
            case ROCKET -> MISSILE;
        };
    }

    static BufferedImage upgrade(Upgrade up) {
        return switch (up) {
            case BLADE -> SWORD;
            case SHOT -> GUN;
            case MAGAZINE -> MAGAZINE;
            case RATE -> RATE;
            case VITALITY -> VITALITY;
            case SPEED -> SPEED;
            case JUMP -> JUMP;
            case ARMOR -> ARMOR;
            case REPAIR -> REPAIR;
        };
    }

    private static BufferedImage sprite(String... rows) {
        int width = java.util.Arrays.stream(rows).mapToInt(String::length).max().orElseThrow();
        var image = new BufferedImage(width, rows.length, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++)
            for (int x = 0; x < rows[y].length(); x++) {
                char cell = rows[y].charAt(x);
                if (cell != '.') image.setRGB(x, y, PALETTE.get(cell).getRGB());
            }
        return image;
    }
    private Sprites() {}
}

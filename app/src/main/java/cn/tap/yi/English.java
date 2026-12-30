package cn.tap.yi;

import java.util.regex.Pattern;

final class English {
    private static final Pattern WORD=Pattern.compile("[A-Za-z]{2,}|\\b[AIa]\\b");
    static boolean accept(String block){return WORD.matcher(block).find();}
}

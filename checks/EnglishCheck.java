package cn.tap.yi;

public final class EnglishCheck {
    public static void main(String[] args){
        for(String text:new String[]{"OK","I","A","Wi-Fi","Please sign in","Hello\nWorld","123 Go!","文档 Settings"}){
            if(!English.accept(text))throw new AssertionError(text);
        }
        for(String text:new String[]{"","12:34","中文","!%","123.45","—"}){
            if(English.accept(text))throw new AssertionError(text);
        }
        System.out.println("14 checks passed");
    }
}

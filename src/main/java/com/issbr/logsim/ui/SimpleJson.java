package com.issbr.logsim.ui;

import java.util.*;

public final class SimpleJson {
    private final String s; private int i;
    private SimpleJson(String s){ this.s=s; }
    public static Map<String,Object> parse(String s){ return new SimpleJson(s).obj(); }

    private void ws(){ while(i<s.length() && Character.isWhitespace(s.charAt(i))) i++; }
    private char ch(){ return s.charAt(i); }

    private Object val(){
        ws();
        char c=ch();
        if (c=='{') return obj();
        if (c=='[') return arr();
        if (c=='"') return str();
        if (c=='t'){ i+=4; return Boolean.TRUE; }
        if (c=='f'){ i+=5; return Boolean.FALSE; }
        if (c=='n'){ i+=4; return null; }
        // number
        int j=i; while(i<s.length() && "-+0123456789.eE".indexOf(s.charAt(i))>=0) i++;
        return Double.valueOf(s.substring(j,i));
    }

    private Map<String,Object> obj(){
        Map<String,Object> m=new LinkedHashMap<>();
        ws(); i++; ws(); // {
        if (ch()=='}'){ i++; return m; }
        while(true){
            String k=str(); ws(); i++; ws(); // :
            Object v=val(); m.put(k,v); ws();
            char c=ch(); i++;
            if (c=='}') break;
        }
        return m;
    }
    private List<Object> arr(){
        List<Object> a=new ArrayList<>();
        ws(); i++; ws(); // [
        if (ch()==']'){ i++; return a; }
        while(true){
            a.add(val()); ws();
            char c=ch(); i++;
            if (c==']') break;
        }
        return a;
    }
    private String str(){
        StringBuilder b=new StringBuilder();
        ws(); i++; // "
        while(true){
            char c=ch(); i++;
            if (c=='"') break;
            if (c=='\\'){ char e=ch(); i++;
                b.append(switch(e){
                    case '"','\\','/' -> e;
                    case 'b'->'\b'; case 'f'->'\f'; case 'n'->'\n'; case 'r'->'\r'; case 't'->'\t';
                    default -> e;
                });
            } else b.append(c);
        }
        return b.toString();
    }
}

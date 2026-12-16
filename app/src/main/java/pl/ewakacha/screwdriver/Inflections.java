package pl.ewakacha.screwdriver;

import java.util.LinkedHashSet;
import java.util.Set;

/** Awaryjne, jednorazowe cofanie regularnych końcówek angielskich. */
final class Inflections {
    private Inflections() {}

    static Set<String> candidates(String word) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (word.length() < 4 || !word.matches("[a-z]+")) return out;
        if (word.endsWith("ies") || word.endsWith("ied")) {
            out.add(word.substring(0, word.length()-3) + "y");
        }
        if (word.endsWith("s") && !word.endsWith("ss")) {
            out.add(word.substring(0, word.length()-1));
            if (word.endsWith("es")) out.add(word.substring(0, word.length()-2));
            if (word.endsWith("ves")) {
                String stem = word.substring(0, word.length()-3);
                out.add(stem + "f");
                out.add(stem + "fe");
            }
        }
        if (word.endsWith("ing")) variants(out, word.substring(0, word.length()-3), false);
        if (word.endsWith("ed")) variants(out, word.substring(0, word.length()-2), true);
        if (word.endsWith("ier")) out.add(word.substring(0, word.length()-3) + "y");
        if (word.endsWith("iest")) out.add(word.substring(0, word.length()-4) + "y");
        if (word.endsWith("er")) comparative(out, word.substring(0, word.length()-2));
        if (word.endsWith("est")) comparative(out, word.substring(0, word.length()-3));
        out.remove(word);
        out.removeIf(s -> s.length() < 2);
        return out;
    }

    static Set<String> familyCandidates(String word) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (word.length() < 5 || !word.matches("[a-z]+")) return out;
        for(String suffix : new String[]{"ness","less","ful","ment","ly","able","ible","ity","ance","ence"}) {
            if(!word.endsWith(suffix)) continue;
            String stem=word.substring(0,word.length()-suffix.length());
            if(stem.length()<3)continue;
            out.add(stem);
            if(stem.endsWith("i")) out.add(stem.substring(0,stem.length()-1)+"y");
            if(stem.endsWith("ab")) out.add(stem.substring(0,stem.length()-2)+"able");
            if(stem.endsWith("ib")) out.add(stem.substring(0,stem.length()-2)+"ible");
            if(suffix.equals("ence"))out.add(stem+"ent");
            if(suffix.equals("ance"))out.add(stem+"ant");
            if(!stem.endsWith("e"))out.add(stem+"e");
        }
        out.remove(word);
        return out;
    }

    private static void comparative(Set<String> out, String stem) {
        // Tylko hipoteza, nigdy nie udajemy pewnego rozpoznania słowa.
        variants(out, stem, false);
    }

    private static void variants(Set<String> out, String stem, boolean past) {
        if (stem.length() < 2) return;
        out.add(stem);
        int n = stem.length();
        char last = stem.charAt(n-1);
        if (last == stem.charAt(n-2) && "bdgklmnprst".indexOf(last) >= 0)
            out.add(stem.substring(0, n-1));
        if (!stem.endsWith("e")) out.add(stem + "e");
        if (past && stem.endsWith("i")) out.add(stem.substring(0,n-1) + "y");
    }
}

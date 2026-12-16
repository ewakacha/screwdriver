package pl.ewakacha.screwdriver;
public class InflectionsTest {
    public static void main(String[] args) {
        String[][] cases={{"cats","cat"},{"boxes","box"},{"stories","story"},{"hoped","hope"},{"stopped","stop"},{"making","make"},{"running","run"},{"happier","happy"},{"nicest","nice"},{"knives","knife"},{"stingers","stinger"},{"walked","walk"}};
        for(String[] pair:cases) {
            if(!Inflections.candidates(pair[0]).contains(pair[1])) throw new AssertionError(pair[0]);
            System.out.println(pair[0]+" -> "+Inflections.candidates(pair[0]));
        }
        if(!Inflections.candidates("a-b").isEmpty() || !Inflections.candidates("is").isEmpty())throw new AssertionError();
        for(String[] pair:new String[][]{{"brittleness","brittle"},{"differently","different"},{"indifference","indifferent"},{"kindness","kind"},{"happiness","happy"},{"agreement","agree"},{"hopeless","hope"}}) {
            if(!Inflections.familyCandidates(pair[0]).contains(pair[1]))throw new AssertionError(pair[0]);
        }
        System.out.println("OK");
    }
}

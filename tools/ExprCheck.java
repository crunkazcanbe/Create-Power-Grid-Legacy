import org.patryk3211.powergrid.electricity.info.customdisplay.Expression;
/** self-check of the meter formula parser: javac -cp build/classes/java/main -d /tmp tools/ExprCheck.java && java -cp build/classes/java/main:/tmp ExprCheck */
public class ExprCheck { public static void main(String[] a) {
  check(Expression.parse("x").eval(3f), 3f);
  check(Expression.parse("I * V").eval(n -> n.equals("I") ? 2f : 5f), 10f);
  check(Expression.parse("sqrt(x) + 2*3").eval(16f), 10f);
  check(Expression.parse("-x / 4").eval(8f), -2f);
  System.out.println("ok"); }
  static void check(float g, float w) { if (Math.abs(g - w) > 1e-5) throw new AssertionError(g + " != " + w); } }

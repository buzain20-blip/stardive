package io.stardive.android;
public final class CommandTest {
  static int n;
  static void check(boolean v) { n++; if(!v) throw new AssertionError("Check "+n); }
  public static void main(String[] ignored){
    check(Commands.parse("calculate 5 times 5").argument().equals("5*5"));
    check(Commands.calculate(Commands.parse("احسب ٥ في ٥").argument()).equals("25"));
    check(Commands.calculate(Commands.parse("احسب ١٠ على ٤").argument()).equals("2.5"));
    check(Commands.parse("افتح الإعدادات").action().equals("settings"));
    check(Commands.parse("افتح الكاميرا").action().equals("open"));
    check(Commands.parse("search for Abu Dhabi").argument().equals("Abu Dhabi"));
    check(Commands.parse("directions to Reem Island").action().equals("maps"));
    check(Commands.parse("draft Hello").action().equals("draft"));
    check(Commands.parse("وقف").action().equals("stop"));
    check(Commands.parse("send money") == null);
    check(Commands.parse("delete the photos") == null);
    check(Commands.create("shell","id") == null);
    check(Commands.create("calculate","2+3+4") == null);
    check(Commands.parse("x".repeat(601)) == null);
    check(Commands.label(" الإعْدادات ").equals("الاعدادات"));
    try { Commands.calculate("1/0"); throw new AssertionError("Division by zero"); }
    catch(ArithmeticException expected) { n++; }
    System.out.println(n+" checks passed");
  }
}

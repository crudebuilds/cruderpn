package org.stylorpn.core

import kotlin.test.*

class CalculatorTest {
    private val names = mapOf("+" to Key.ADD, "-" to Key.SUB, "*" to Key.MUL, "/" to Key.DIV, "^" to Key.POW, "." to Key.DOT, "," to Key.ENTER,
        "'" to Key.FORMULA, "()" to Key.PAREN, "π" to Key.PI, "%" to Key.PCT, "+%" to Key.PCT_ADD, "-%" to Key.PCT_SUB, "%ch" to Key.PCT_CHANGE, "%t" to Key.PCT_TOTAL)

    /** Keys separated by spaces. Numbers are typed digit by digit and "," is ENTER. */
    private fun keys(s: String, from: Session = Session()) = s.split(' ').flatMap { t ->
        names[t]?.let(::listOf) ?: if (t[0].isDigit() || t[0] == '.') t.map { when (it) { '.' -> Key.DOT; 'E' -> Key.EEX; else -> Key.digit(it - '0') } }
        else listOf(Key.valueOf(t.uppercase()))
    }.fold(from, Calculator::press)

    private fun Session.shown() = now.stack.joinToString(" | ") { Format.show(it) }
    private fun check(keys: String, want: String) { val s = keys(keys); assertEquals("", s.message, keys); assertEquals(want, s.shown(), keys) }
    private fun error(keys: String, want: String, stack: String = "") { val s = keys(keys); assertEquals(want, s.message, keys); assertEquals(stack, s.shown(), keys) }

    @Test fun rpn() {
        check("12 , 30 +", "42"); check("3 spc 4 *", "12"); check("5 , neg", "-5"); check("5 neg ,", "-5"); check("7 , ,", "7 | 7")
        check("1 , 2 , 3 rot", "2 | 3 | 1"); check("1 , 2 over", "1 | 2 | 1"); check("1 , 2 swap", "2 | 1"); check("1 , 2 , back", "1")
        check("12 back ,", "1"); check("1 , 5 on", "1"); check("1 , 2 clear", ""); check("1 , 2 drop", "1")
        check("3 , 4 + 2 *", "14"); check("10 , 3 -", "7")
    }

    @Test fun entry() {
        check("1.5E3 ,", "1500"); check("9E5 neg ,", "0.00009"); check("eex 3 ,", "1000"); check("1.2.5 ,", "1.25"); check("5 eex ,", "5")
        check("5 eex neg ,", "5"); check(".5 ,", "0.5"); check("5. ,", "5"); error("9E9999 ,", "Overflow"); check("5 neg neg ,", "5")
    }

    @Test fun fractions() {
        check("1 , 3 /", "1/3"); check("1 , 3 / 1 , 4 / +", "7/12"); check("1 , 3 / ab", "0.333333333333"); check("1 , 3 / ab ab", "1/3")
        check("1.5 , 3 /", "0.5"); check("1.5 , 3 / ab", "1/2"); check("1. , 3 / 3 *", "1"); check(".1 , .2 +", "0.3"); check("4 inv", "1/4")
        check("2 , 3 neg ^", "1/8"); check("6 , 3 /", "2"); check("12.5 , ab", "25/2"); error("2 sqrt ab", "No simple fraction", "1.41421356237")
    }

    @Test fun everyday() {
        check("200 , 15 %", "30"); check("100 , 19 +%", "119"); check("80 , 25 -%", "60"); check("80 , 100 %ch", "25"); check("200 , 50 %t", "25")
        check("19.99 , 3 *", "59.97"); check("10 , 3 / round2", "3.33"); check("2.675 round2", "2.68"); check("2.675 neg round2", "-2.68")
        check("1.035 , 30 ^", "2.8067937047"); check("1.0002 , 3650 ^", "2.07492915251")
    }

    @Test fun rootsAndPowers() {
        check("9 sqrt", "3"); check("9 , 4 / sqrt", "3/2"); check("2 sqrt", "1.41421356237"); check("2 sqrt 2 ^", "2"); check("2E300 , sqrt", "1.41421356237E150"); check("3E301 neg , sqrt", "5.47722557505E-151"); check("0 sqrt", "0"); check("1E10 , 1 + sqrt", "100000.000005"); check(".0001 sqrt", "0.01")
         check("8 , 1 , 3 / ^", "2")
        check("2 , 100 ^", "1.26765060023E30"); check("9 , .5 ^", "3"); check("0 , 0 ^", "1"); check("8 neg , 3 ^", "-512")
        error("9 , 99999 ^", "Overflow", "9"); error("2 neg sqrt", "No real result"); error("8 neg , .3 ^", "No real result", "-8"); error("0 , 1 neg ^", "Division by zero", "0")
        check("9 , 9 ^ 9 ^", "1.96627050476E77")
    }

    @Test fun formulasWaitForEval() {
        check("' 1 / 3 + 1 / 4 ,", "1/3+1/4"); check("' 1 / 3 + 1 / 4 eval", "7/12"); check("' 1 / 3 + 1 / 4 , eval", "7/12")
        check("' 2 * () 3 + 4 right eval", "14"); check("' 2 * () 3 + 4 right * 2 eval", "28"); check("' 2 () 3 + 4 eval", "14"); check("' sqrt () 9 + 7 eval", "4"); check("' 2 ^ 3 ^ 2 eval", "512")
        check("' 2 neg ^ 2 eval".replace("2 neg ^", "neg 2 ^"), "-4"); check("' 10 - 3 - 2 eval", "5"); check("' 1 + 2 * 3 , 1 +", "8"); check("' 2 ^ neg 1 eval", "1/2")
        check("' 1.5 * 2 eval", "3"); check("' 12 ,", "12"); check("' ,", ""); error("' 1 + ,", "Syntax error"); assertEquals("'1+", keys("' 1 + ,").now.line)
        error("' 1 / 0 , eval", "Division by zero", "1/0")
    }

    @Test fun memory() {
        check("19 , ' var1 sto 100 var1 +%", "119"); check("19 , ' var1 sto ' var1 rcl", "19"); check("5 sto4 ' 2 var4 + 1 eval", "11")
        check("5 sto1 ' var1 * 2 , 7 sto1 eval", "14"); error("5 sto2 ' var2 purge var2", "B is empty"); error("5 , 6 sto", "Needs a name like 'A", "5")
        error("' var3 , eval", "C is empty", "C"); assertEquals(emptyMap(), keys("3 sto1 undo").now.memory)
    }

    @Test fun moreFunctions() {
        check("7 sq".replace("sq", "square"), "49"); check("27 , 3 root", "3"); check("π 2 *", "6.28318530718"); check("' 2 π eval", "6.28318530718")
        check("7.5 ip", "7"); check("7.5 neg ip", "-7"); check("7.25 fp", "0.25"); check("17 , 5 mod", "2"); check("17 neg , 5 mod", "3"); check("5.5 , 2 mod", "1.5")
        check("3 , 8 min", "3"); check("3 , 8 max", "8"); check("4 neg abs", "4"); check("1 , 2 dup2", "1 | 2 | 1 | 2"); check("1 , 2 , 3 drop2", "1"); check("5 , 6 depth", "5 | 6 | 2")
        check("1 , 4 / to_num", "0.25"); error("5 , 0 mod", "Division by zero", "5")
    }

    @Test fun cursorKeys() {
        check("125 left back ,", "15"); check("125 up del ,", "25"); check("15 left 2 ,", "125"); check("15 up neg ,", "-15"); check("15 left neg down 0 ,", "-150")
        check("1 , 2 , right", "2 | 1"); check("1 , 2 + left", "1"); check("' 1 + 2 up 3 eval", "33"); check("1 , 2 del", "1"); check("1 , 2 , del", "")
        check("12.5 , down back 6 ,", "12.6"); check("1 , 3 / edit back 4 , eval", "1/4"); check("12 , down 3 on", "12"); check("1 , 3 / ab edit ,", "0.333333333333")
        assertEquals("12", Session.decode(keys("12 , down 3").encode()).shown())
    }

    @Test fun interactiveStack() {
        val s = "1 , 2 , 3 , 4 ,"
        check("$s up up up pick", "1 | 2 | 3 | 4 | 2"); check("$s up up up roll", "1 | 3 | 4 | 2"); check("$s up up up rolld", "1 | 4 | 2 | 3")
        check("$s up up dropn", "1 | 2"); check("$s up up keep", "3 | 4"); check("$s up up up back", "1 | 3 | 4"); check("$s up up drop undo", "1 | 2 | 3 | 4")
        assertEquals(4, keys("$s up up up up up up").pointer); assertEquals(0, keys("$s up up enter").pointer); check("$s up up enter", "1 | 2 | 3 | 4"); assertEquals(0, keys("1 , up back").pointer)
        check("$s up up +", "1 | 2 | 7"); assertEquals("1 | 2 | 4", Calculator.remove(keys(s), 2).shown()); assertEquals("1 | 2 | 3 | 4", Calculator.remove(keys(s), 9).shown())
        assertEquals("2" to "9", Calculator.remove(keys("1 , 2 , 9"), 2).let { it.shown() to it.now.line })
    }

    @Test fun penWriting() {
        fun w(vararg i: Ink) = i.fold(Session(), Calculator::write)
        assertEquals("12", w(Ink("12")).now.line); assertEquals("42", w(Ink("12"), Ink("30", '+')).shown()); assertEquals("7/12", w(Ink("1/3+1/4", '=')).shown())
        assertEquals("1/3+1/4", keys(",", w(Ink("1/3+1/4"))).shown()); assertEquals("5", w(Ink("12"), Ink("7"), Ink(null, '-')).shown()); assertEquals("Too few arguments", w(Ink(null, '+')).message)
    }

    @Test fun errorsKeepEverything() {
        error("+", "Too few arguments"); error("1 , 0 /", "Division by zero", "1"); error("0 inv", "Division by zero"); assertEquals("0", keys("1 , 0 /").now.line)
        error("0 , 5 %ch", "Division by zero", "0"); assertEquals("", keys("1 , 0 / 5").message)
    }

    @Test fun undoTakesBackOperations() {
        assertEquals("1 | 2", keys("1 , 2 , + undo").shown()); assertEquals("Nothing to undo", keys("undo").message); assertEquals("12", keys("12 , 34 undo").now.line)
        assertEquals("1 | 2 | 3", keys("1 , 2 , 3 , clear undo").shown())
    }

    @Test fun savesAndRestores() {
        val s = keys("1.5 , 1 , 3 / ' 1 / 3 + var1 , 19 sto1 42")
        assertEquals(s.now, Session.decode(s.encode()).now); assertEquals(State(), Session.decode(Session().encode()).now)
        for (junk in listOf(null, "", "rubbish", "stylo1", "stylo1\n\nfx/y", "stylo1\n\n\n")) assertEquals(Session(), Session.decode(junk))
    }

    @Test fun staysFastWithLongFractions() {
        var s = Session(); val t = System.nanoTime()
        for (n in 1..600) s = keys(if (n == 1) "1 ," else "$n inv +", s)
        assertEquals("6.97", s.shown().take(4)); assertTrue(System.nanoTime() - t < 3_000_000_000)
    }
}

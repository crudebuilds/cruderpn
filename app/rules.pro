# Symja and its number library look classes up by name.
# Drawing, images and other programs' formats are not among them, and of those the app needs next to nothing.
-keep class !org.matheclipse.core.builtin.CompilerFunctions,!org.matheclipse.core.convert.**,!org.matheclipse.core.graphics.**,!org.matheclipse.core.sympy.**,!org.matheclipse.core.tensor.**,org.matheclipse.core.** { *; }
-keep class org.matheclipse.parser.** { *; }
-keep class org.apfloat.** { *; }
# The command Compile translates into Java, with a whole compiler. The app doesn't use it, and Android couldn't load what comes out.
-assumenosideeffects class org.matheclipse.core.builtin.CompilerFunctions { *** compile(...) return null; }
-dontobfuscate
# Desktop windows, build tools and annotations that Symja's libraries mention and this app never reaches.
-dontwarn java.awt.**,javax.imageio.**,java.lang.management.**
-dontwarn javax.lang.model.**,javax.annotation.concurrent.**,org.osgi.framework.**,aQute.bnd.annotation.**,edu.umd.cs.findbugs.annotations.**

package io.github.crudebuilds.cruderpn.core

/** The requirements in SPEC.md that a test checks. `SpecTest` makes sure that none is left out. */
annotation class Spec(vararg val ids: String)

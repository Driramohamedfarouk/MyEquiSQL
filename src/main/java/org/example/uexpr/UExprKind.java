package org.example.uexpr;

// See "5.1 Built-in Rule Verifier" in "WeTune" paper
public enum UExprKind {
    TABLE, // R(t) - a table relation (multiplicity of tuple t in R)
    MULTIPLY, // e1 x e2 x ...
    ADD, // e1 + e2 + ...
    SUMMATION, // Σ{x,y,...}(e) - unbounded summation
    PREDICATE, // [p] - converts boolean predicate to 0 or 1
    DISTINCT, // ||e|| - converts any positive count to 1
    RAW_PREDICATE,
    NOT, // !e - converts any positive count to 0
    IS_NULL_PREDICATE, // [IsNull(a(t))]
    CONCAT_PREDICATE, // [ t = concat(t0, t1)]
    EQUIJOIN_PREDICATE, // [al(tl) = ar(tr)]
    TRIVIAL_PREDICATE // [true] or [false]
}
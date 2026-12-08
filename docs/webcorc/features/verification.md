# ✅ Verification

WebCorC proves the correctness of CbC programs with the deductive verifier [KeY](https://www.key-project.org/) (version 3.0). For each refinement, WebCorC generates the side conditions of the applied [refinement rule](../../theory/cbc/theory.md#refinement-rules) as proof obligations, and KeY tries to prove them automatically. Once every refinement is verified, the program is correct by construction with respect to its specification.

## ▶️ Running a Verification

!!! note "Save first"
    Save the project in the project explorer before the first verification. After that, starting a verification saves the current state automatically.

- **One refinement:** click **verify** in the top-right corner of a refinement box. This proves only the side conditions of that refinement.
- **Whole program:** click **Verify** in the top bar. This proves all refinements of the program at once.

## 🚦 Results

- **In the editor:** each refinement box shows its status: *verified* in green, or failed in red.
- **In the Console tab:** on the right-hand side, WebCorC lists the results and explains why a proof failed.
- **After changes:** editing a refinement marks it, the refinements below it, and its parent refinements as unverified, so you can see what needs to be verified again.

## 📁 Proof Files

For every verified refinement, WebCorC writes a KeY problem file (`.key`) with the proof obligation, and KeY writes the resulting proof (`.proof`). Both are stored in the project under `proofs/<refinement name>/` and appear in the project explorer, so you can inspect them or load them in KeY yourself. Each run creates new, numbered files, so earlier proofs are kept.

The verification also uses these project files:

- `include/*.key`: KeY definitions, e.g. `include/generatedPredicates.key`, which WebCorC generates from the predicates you define,
- `javaSrc/*.java`: Java source files whose methods your program calls.

!!! tip "Failed proofs"
    A failed proof does not always mean the code is wrong. The specification may be too weak, for example a missing intermediate condition or loop invariant, or KeY may not find the proof automatically. Check the code and the conditions of the failed refinement.

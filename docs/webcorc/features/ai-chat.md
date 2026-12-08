# 🤖 AI Chat

WebCorC includes an **AI chat** that supports you while you build programs with Correctness-by-Construction (CbC). It is aimed mainly at developers who are new to formal methods. The chat can:

- **explain formal specifications** in natural language,
- **answer questions** about the CbC methodology, and
- **synthesize Java code** for assignment refinements from their specification.

The AI supports you but does not replace you. Generated code is never inserted into your program automatically, and only the deductive verifier [KeY](https://www.key-project.org/) decides whether a refinement is correct.

## 🧭 Overview

The figure shows an assignment refinement in the editor (left) and the AI chat (right).

![Assignment refinement and AI chat in WebCorC](../../figures/ai-chat/refinement-and-chat.png)

| Marker | Element |
|---|---|
| ① | Pre- and postcondition of the refinement |
| ② | Input field for the Java statement |
| ③ | Verification status of the refinement |
| ④ | **Explain** button (sparkles icon) next to a condition |
| ⑤ | **Synthesize statement with AI** button (AI chip icon) in the statement field |
| ⑥ | System message that starts a synthesis |
| ⑦ | Code suggested by the selected model |
| ⑧ | Model selection |

## 💬 Explaining Specifications and Asking Questions

- **Explain a condition:** click the sparkles icon ④ next to a precondition, postcondition, or other condition. The chat answers with a one-sentence explanation of the formal specification.
- **Ask a question:** type into the *Ask me a question..* field at the bottom of the chat and press the send icon. You can ask, for example, why a side condition fails or how a refinement rule works.
- **Conversation history:** the chat remembers earlier messages, so you can ask follow-up questions. Click the trash icon to delete the history and start a new conversation.

## ⚙️ Synthesizing Statements

Most refinement rules only add structure: the repetition rule creates the loop, and the selection rule creates the branches. The **assignment** rule is different, because you have to write the concrete Java code yourself. Such refinements are leaves of the refinement tree. The synthesis feature generates this code from the specification.

**How to use it:**

1. Create an assignment refinement. Its pre- and postcondition ① are taken over from the parent refinement.
2. Click the AI chip icon ⑤ in the statement field ②.
3. The chat shows a system message ⑥, and the selected model answers with suggested Java code ⑦.
4. Check the suggestion and copy it into the statement field ② if it fits.
5. Verify the refinement ③ as usual. Only the verification with KeY shows whether the code meets the specification.

**What the model receives:** besides the pre- and postcondition of the refinement, WebCorC sends the context needed for code that fits into the program:

- the declared variables with their types, and which of them the statement may change,
- the program invariants, as part of the pre- and postcondition,
- whether the statement is the body of a loop,
- existing source files of the project, so that available methods can be called.

**Rules for generated code:** the prompt restricts the model to code that fits into a single refinement step. The generated code:

- only changes variables that may be changed and introduces no new variables,
- consists only of assignments and method calls, possibly several in a row,
- contains no control flow (`if`, loops, `switch`, `try`, `?:`) and no `return`; return values are assigned to `ret` if that variable exists,
- keeps array accesses within the bounds implied by the precondition,
- decreases the loop variant inside loop bodies,
- establishes the complete postcondition, not just a minimal syntactic change.

If an assignment needs control flow, refine it further with the selection or repetition rule instead.

## 🧠 Model Selection

Choose the model with the button at the bottom left of the chat ⑧. You can pick between **GPT** (OpenAI), **Claude** (Anthropic), **Grok** (xAI), and **Gemini** (Google).

Claude is the default because it gave the best results for synthesis in our evaluation: 80.7% of the generated statements on 57 CbC specifications were correct, and the results were the most reproducible across repeated runs. All evaluated models did better than the classic, non-LLM synthesis approach. Other models may still work better for a particular task, so you can switch at any time.

!!! warning "Always verify"
    LLM output is not deterministic: the same request can give different code, and the code can be wrong. Treat every suggestion as a proposal and verify the refinement before you rely on it.

!!! note "Data sent to AI providers"
    To answer, WebCorC sends your question and the relevant parts of your program, such as conditions, variables, and source files, to the provider of the selected model. Do not use the AI features with code you are not allowed to share.

## 📚 Further Reading

M. Kodetzki, H. Grimm, F. Demmler, I. Schaefer: *LLM-based Program Synthesis in Correctness-by-Construction Engineering*. ISoLA 2026. [doi:10.1007/978-3-032-40121-2_14](https://doi.org/10.1007/978-3-032-40121-2_14)

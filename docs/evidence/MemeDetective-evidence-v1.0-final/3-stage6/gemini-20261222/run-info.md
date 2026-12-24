# Gemini rerun via Antigravity (formal second-model run)
- 2026-12-22 14:47 UTC onward, run by yu in Antigravity 2.42.0 with the model yu selected (reported: Gemini neon high).
  Antigravity metadata shows only an internal model placeholder (MODEL_PLACEHOLDER_M530), not a public name.
- Each prompt: its own new conversation via Antigravity agentapi new-conversation, empty workspace (~/s6-gemini-empty).
- Final answer = the agent's final JSON reply. In 3 of 20 conversations the agent called its own search_web tool before
  answering (01-c01-baseline x3, 02-c01-domain x1, 20-c10-domain x1); recorded in answers.json, not removed.
- Conversation databases copied to conversations/ as evidence. 9 new live Tavily queries; others reused (12/11 or the first 12/22 run).
- The first 12/22 run (single chat, whole file pasted) is kept in ../gemini-20261222 as a non-independent record only.

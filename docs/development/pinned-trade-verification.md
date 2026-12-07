# Pinned items and trade verification

The 0.1.0 alpha supports viewing and pinning `/show` tooltips independently of trade verification. Trade checks use the items inspected or selected in the trade window.

## Findings from live Hypixel testing

- The original server trade title arrived with a shortened seller name in a five-row menu. The same seller's incoming and outgoing trade request chat lines contained their full 16-character username. LLU now reads the whole title and can use player metadata attached to the partner name when it is present. That metadata was absent in the observed shortened title.
- Full usernames in request messages are useful context. The logs showed two incoming requests from different players in the same second. No name-bearing acceptance signal tied a request to the opening trade window in the observed logs. Expiry, cancellation, and completion messages can invalidate pending state.
- The observed Flawless Citrine Gemstone `/show` arrived as a text hover without a nested raw item payload. The offered trade stack had a UUID. The visible name and lore can support a details-only comparison if both sources provide consistent text. The captures establish neither full item identity nor that the two lore formats match.

## Future linkage

Validate that the original server-provided accept action identifies the full requester. If it does, a player-initiated acceptance could be associated once with the next compatible trade screen in a short window. Clear the association on expiry, cancellation, close, or session change. Leave stale or ambiguous matches unresolved. Validate paired lore samples before normalizing specific presentation differences. A text-only pin can never inherit a UUID from the offered stack.

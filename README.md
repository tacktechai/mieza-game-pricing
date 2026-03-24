# mieza-game-pricing

A competitive pricing game for [Mieza](https://mieza.ai) equilibrium solvers. Computes equilibrium pricing strategies in markets with multiple firms and heterogeneous buyer segments.

## Game Structure

1. **Firms** simultaneously choose pricing menus (bundles of offers)
2. **Buyer segments** observe all menus and choose the best offer (or outside option)
3. **Payoffs** computed from revenue, margin, and market share weighted by firm objectives

Hidden information: firms don't observe rival menus when choosing. Buyers have heterogeneous feature preferences and price sensitivities.

## Dependencies

Built on the [Mieza Clojure SDK](https://github.com/tacktechai/mieza-clj-sdk) (`ExtensiveFormGame` protocol + pricing domain entities).

## Usage

```clojure
;; deps.edn
{:deps {mieza/game-pricing {:git/url "https://github.com/tacktechai/mieza-game-pricing.git"
                             :git/sha "..."}}}
```

```clojure
(require '[josh.game.library.pricing-game.core :as pricing])
(require '[josh.game.library.pricing-game.schema :as schema])
```

## Running tests

```bash
clj -M:test
```

## License

MIT

# Pricing Game

When multiple firms compete on pricing and packaging, the right strategy
depends on what competitors and customers will do. A pricing game lets you
compute equilibrium pricing strategies instead of guessing.

## Who this is for

Any team that sets prices in a competitive market with differentiated products.
You define the competing firms, their menus, and the buyer segments. The
solver finds the pricing strategy that no competitor can exploit.

## How it works

You describe your market as a **gameform**: the firms, their possible menus
(bundles of offers), and the buyer types with their preferences. The solver
treats this as a simultaneous-move game:

- Each firm independently selects a menu to publish
- Buyer types observe the published menus and choose the best offer (or walk away)
- Payoffs reflect revenue, margin, and market share based on buyer choices

Because firms choose simultaneously, no firm can condition on another's price.
The solver finds the Nash equilibrium: the mixed strategy over menus where no
firm benefits from deviating.

## What you learn

- Which menu to publish given your competitive landscape
- How sensitive your optimal strategy is to rival behavior
- Where buyer self-selection creates or destroys margin
- Whether a price cut gains share or just destroys value

(ns josh.game.library.pricing-game.schema
  "Gameform schema for the pricing game.

   Composes SDK entity schemas (firm, buyer-type, etc.) into the full
   Malli schema that validates pricing game configurations."
  (:require
   [mieza.sdk.entities.buyer-type :as buyer-type]
   [mieza.sdk.entities.choice-context :as choice-context]
   [mieza.sdk.entities.common :as common]
   [mieza.sdk.entities.firm :as firm]
   [mieza.sdk.entities.objective-weights :as objective-weights]))

(def used-entities
  "SDK entities consumed by the pricing game."
  [:firm
   :buyer-type
   :offer
   :menu
   :choice-context
   :objective-weights
   :outcome])

(def schema
  "Malli gameform schema for the pricing game."
  [:and
   [:map
    [:market_size {:default 1000} common/MarketSize]
    [:buyer_types [:vector {:min 1 :max 5} buyer-type/schema]]
    [:firms [:vector {:min 2 :max 5} firm/schema]]
    [:choice_model {:default {:outside_option_utility 0.0}} choice-context/schema]
    [:objectives {:default {:revenue_weight 0.0 :margin_weight 1.0 :share_weight 0.0}} objective-weights/schema]]
   common/BuyerTypeDistributionValidator])

(def game-declaration
  "Canonical shelf + Malli declaration for the pricing game."
  {:id :pricing-game
   :name "Pricing Game"
   :perfect-information? false
   :player-counts [3 4 5 6 7 8 9 10]
   :entities used-entities
   :schema schema})

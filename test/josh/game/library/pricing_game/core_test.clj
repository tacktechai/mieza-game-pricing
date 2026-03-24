(ns josh.game.library.pricing-game.core-test
  "Tests for the pricing-game strategic context."
  (:require
   [clojure.test :refer [deftest is testing use-fixtures]]
   [josh.game.library.pricing-game.core :as pricing]
   [mieza.sdk.protocols :as ef]
   [mieza.game.db :refer [get-game]]
   [tacktech.test-utils :as tu]))

(use-fixtures :once tu/global-test-fixture)

(def base-config
  {:market_size 100
   :buyer_types [{:id "price_sensitive"
                  :name "Price Sensitive"
                  :share 0.6
                  :base_utility 20.0
                  :price_sensitivity 1.0
                  :feature_weights {"seats" 1.0}}
                 {:id "power_user"
                  :name "Power User"
                  :share 0.4
                  :base_utility 40.0
                  :price_sensitivity 0.5
                  :feature_weights {"seats" 2.0}}]
   :firms [{:name "Acme"
            :menus [{:id "starter"
                     :name "Starter"
                     :offers [{:id "starter_offer"
                               :name "Starter Offer"
                               :price 10.0
                               :marginal_cost 2.0
                               :features {"seats" 1.0}}]}]}
           {:name "RivalCo"
            :menus [{:id "expensive"
                     :name "Expensive"
                     :offers [{:id "expensive_offer"
                               :name "Expensive Offer"
                               :price 30.0
                               :marginal_cost 2.0
                               :features {"seats" 1.0}}]}]}
           {:name "PremiumCo"
            :menus [{:id "premium"
                     :name "Premium"
                     :offers [{:id "premium_offer"
                               :name "Premium Offer"
                               :price 60.0
                               :marginal_cost 8.0
                               :features {"seats" 2.0}}]}]}]
   :choice_model {:outside_option_utility 0.0}
   :objectives {:margin_weight 1.0}})

;; With this config each firm has 1 menu, so menu selection is action 0.
;; After pricing, the offer table is:
;;   0 = Acme's starter_offer
;;   1 = RivalCo's expensive_offer
;;   2 = PremiumCo's premium_offer
;;   3 = outside option

(deftest buyer-types-and-firms-are-explicitly-supported
  (testing "The pricing game supports multiple buyer types and multiple firms."
    (let [game (pricing/new-game base-config)
          after-pricing (-> game (ef/act 0) (ef/act 0) (ef/act 0))
          terminal (-> after-pricing (ef/act 0) (ef/act 1))
          result (vec (ef/outcomes terminal))]
      (is (= 5 (count (ef/players game))))
      (is (= [0 1 2 3] (vec (ef/actions after-pricing))))
      (is (ef/terminal? terminal))
      (is (> (nth result 0) 0))   ; Acme margin from buyer 0 choosing Acme offer
      (is (> (nth result 1) 0))   ; RivalCo margin from buyer 1 choosing RivalCo offer
      (is (= 0 (nth result 2)))   ; PremiumCo got nothing
      (is (> (nth result 3) 0))   ; buyer 0 utility
      (is (> (nth result 4) 0)))));buyer 1 utility

(deftest outside-option-is-an-explicit-buyer-action
  (testing "Buyer players can reject all menus."
    (let [config (assoc-in base-config [:firms 0 :menus 0 :offers 0 :price] 1000.0)
          game (pricing/new-game config)
          after-pricing (-> game (ef/act 0) (ef/act 0) (ef/act 0))
          outside-idx (last (ef/actions after-pricing))
          terminal (-> after-pricing (ef/act outside-idx) (ef/act outside-idx))
          result (vec (ef/outcomes terminal))]
      (is (= 0 (nth result 0)))
      (is (= 0 (nth result 1)))
      (is (= 0 (nth result 2))))))

(deftest pricing-game-is-registered
  (testing "The pricing-game strategic context is available through the registry."
    (is (get-game :pricing-game))))

(deftest gameform-produces-simultaneous-structure
  (testing "All firms move first under hidden information; buyers act after menus are revealed."
    (let [game (pricing/new-game base-config)]
      (is (= [0] (vec (ef/actions game))))
      (is (some? (ef/observe game (first (ef/players game)))))
      (is (= [0] (vec (ef/actions (ef/act game 0)))))
      (is (= [0] (vec (ef/actions (-> game (ef/act 0) (ef/act 0)))))))))

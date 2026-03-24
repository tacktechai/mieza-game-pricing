(ns josh.game.library.pricing-game.core
  "Game library for pricing and packaging competition under hidden information.

   Turn structure:

   1. Each firm chooses a menu (simultaneous — no firm sees another's choice)
   2. Each buyer-type player observes the chosen menus and picks an offer
      or the outside option
   3. Payoffs are derived from the buyer choices

   Actions are integer indices. For firms, action i selects the i-th menu.
   For buyers, actions index into a flattened offer table built from the
   chosen menus, with the last action being the outside option."
  (:require
   [josh.game.library.pricing-game.schema :as pricing-schema]
   [mieza.sdk.array :refer [coll->ByteArray]]
   [mieza.sdk.math :as math]
   [mieza.sdk.players :refer [->ChancePlayer]]
   [mieza.sdk.protocols :as ef]))

(def game-form-schema pricing-schema/schema)

(defn- all-firms
  "The firms vector from the config."
  [config]
  (:firms config))

(defn- offer-utility [buyer-type offer]
  (let [weights (:feature_weights buyer-type)
        features (:features offer)
        ks (keys weights)
        weights-vec (mapv (fn [k] (double (get weights k 0.0))) ks)
        features-vec (mapv (fn [k] (double (get features k 0.0))) ks)]
    (- (+ (double (:base_utility buyer-type)) (math/dot weights-vec features-vec))
       (* (double (:price_sensitivity buyer-type))
          (double (:price offer))))))

(def ^:private zero-metrics {:revenue 0.0 :margin 0.0 :share 0.0})

(def ^:private metric-keys [:revenue :margin :share])
(def ^:private weight-keys [:revenue_weight :margin_weight :share_weight])

(defn- objective-score [metrics objectives]
  (math/dot (mapv (fn get-metric [k] (double (get metrics k 0.0))) metric-keys)
            (mapv (fn get-weight [k] (double (get objectives k 0.0))) weight-keys)))

(defn- build-offer-table
  "Flatten chosen menus into a vector of {:offer ... :owner-idx ...}.
   The outside option is not included — it's implied as the last action."
  [chosen-menus]
  (into []
        (mapcat (fn build-firm-offers [firm-idx menu]
                  (mapv (fn tag-offer [offer] {:offer offer :owner-idx firm-idx})
                        (:offers menu)))
                (range) chosen-menus)))

(defn- build-offer-labels [firms chosen-menus]
  (conj
   (into []
         (mapcat (fn firm-offer-labels [firm menu]
                   (mapv (fn label-offer [offer] (str (:name firm) ": " (:name offer)))
                         (:offers menu)))
                 firms chosen-menus))
   "Outside Option"))

(defn- menus-from-acts
  "Extract the chosen menus from the pricing-stage actions (integer indices)."
  [firms acts]
  (mapv (fn pick-menu [firm act-idx]
          (nth (:menus firm) act-idx))
        firms acts))

(defn- buyer-choice-outcome [config buyer-type offer-table firm-count buyer-action]
  (let [segment-size (* (double (:market_size config))
                        (double (:share buyer-type)))
        outside? (= buyer-action (count offer-table))]
    (if outside?
      (let [utility (double (get-in config [:choice_model :outside_option_utility] 0.0))]
        {:firms (vec (repeat firm-count zero-metrics))
         :buyer-payoff (* segment-size utility)})
      (let [{:keys [offer owner-idx]} (nth offer-table buyer-action)
            price (double (:price offer))
            cost (double (:marginal_cost offer))
            chosen-metrics {:revenue (* segment-size price)
                            :margin (* segment-size (- price cost))
                            :share (double (:share buyer-type))}
            utility (offer-utility buyer-type offer)]
        {:firms (mapv (fn firm-metrics [idx]
                        (if (= idx owner-idx) chosen-metrics zero-metrics))
                      (range firm-count))
         :buyer-payoff (* segment-size utility)}))))

(defn- aggregate-outcomes [config offer-table firm-count buyer-actions]
  (reduce
   (fn aggregate-step [acc [buyer-type buyer-action]]
     (let [result (buyer-choice-outcome config buyer-type offer-table firm-count buyer-action)]
       {:firms (mapv (fn merge-firm [a b] (merge-with + a b))
                     (:firms acc) (:firms result))
        :buyers (conj (:buyers acc) (:buyer-payoff result))}))
   {:firms (vec (repeat firm-count zero-metrics))
    :buyers []}
   (map vector (:buyer_types config) buyer-actions)))

(defn- payoff-vector [config offer-table firm-count acts]
  (let [buyer-actions (subvec acts firm-count)
        metrics (aggregate-outcomes config offer-table firm-count buyer-actions)
        objectives (:objectives config)]
    (into (mapv (fn score-firm [m] (objective-score m objectives)) (:firms metrics))
          (:buyers metrics))))

(defn- player-observation [firm-count acts]
  (let [turn-index (count acts)]
    (if (< turn-index firm-count)
      [turn-index]
      (into [(- turn-index firm-count)] (subvec acts 0 firm-count)))))

(defrecord PricingGame
  [^clojure.lang.PersistentVector players
   ^clojure.lang.PersistentVector acts
   ^clojure.lang.PersistentVector firms
   ;; Cached at pricing->buyer transition; nil during pricing stage
   offer-table
   offer-labels
   buyer-action-count
   firm-count
   config]

  ef/ExtensiveFormGame
  (players [{players :players}] players)

  (actions [_]
    (let [turn (count acts)]
      (if (< turn firm-count)
        (vec (range (count (:menus (nth firms turn)))))
        (vec (range buyer-action-count)))))

  (actions-labels [_]
    (let [turn (count acts)]
      (if (< turn firm-count)
        (mapv :name (:menus (nth firms turn)))
        offer-labels)))

  (history [_] acts)

  (act [this action]
    (let [new-acts (conj acts action)]
      (if (= (count new-acts) firm-count)
        (let [chosen-menus (menus-from-acts firms new-acts)
              ot (build-offer-table chosen-menus)]
          (assoc this
                 :acts new-acts
                 :offer-table ot
                 :offer-labels (build-offer-labels firms chosen-menus)
                 :buyer-action-count (inc (count ot))))
        (assoc this :acts new-acts))))

  (terminal? [_]
    (= (count players) (count acts)))

  (terminal? [this _]
    (ef/terminal? this))

  (observe [_ _]
    (coll->ByteArray (player-observation firm-count acts)))

  (turn [_]
    (when (< (count acts) (count players))
      (nth players (count acts))))

  (outcomes [this]
    (if (ef/terminal? this)
      (int-array (mapv (fn round-payoff [x] (int (Math/round (double x))))
                       (payoff-vector config offer-table firm-count acts)))
      (int-array (repeat (count players) 0))))

  (outcome [this player]
    (aget ^ints (ef/outcomes this)
          (.indexOf ^clojure.lang.PersistentVector players player))))

(defn- make-players [config]
  (let [firms (all-firms config)]
    (into (mapv (fn make-firm-player [f] (->ChancePlayer false (select-keys f [:name]))) firms)
          (mapv (fn make-buyer-player [b] (->ChancePlayer false (select-keys b [:name])))
                (:buyer_types config)))))

(defn new-game
  ([config] (new-game config nil))
  ([config players]
   (let [ps (or players (make-players config))
         firms (all-firms config)]
     (map->PricingGame
      {:players (vec ps)
       :acts []
       :firms firms
       :offer-table nil
       :offer-labels nil
       :buyer-action-count nil
       :firm-count (count firms)
       :config config}))))

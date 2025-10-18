(ns stomtrooper.core
  (:require [stomtrooper.server :as server]
            [stomtrooper.events :as events]
            [stomtrooper.point :as point]
            [stomtrooper.reflection-hacks :as reflection-hacks])
  (:import [net.minestom.server MinecraftServer]
           [net.minestom.server.item ItemStack ItemStackImpl]
           [net.minestom.server.instance.block Block]
           [net.minestom.server.instance InstanceManager IChunkLoader Instance SharedInstance InstanceContainer]
           [net.minestom.server.utils.chunk ChunkSupplier]
           [net.minestom.server.instance.generator Generator GenerationUnit UnitModifier]
           [net.minestom.server.entity GameMode Player]
           [net.kyori.adventure.text TextComponent Component]
           [java.util UUID Arrays])
  (:gen-class))

(set! *warn-on-reflection* true)

; protocols
(reflection-hacks/idiofy-static-value-class net.minestom.server.item.Material) ; keep me fully qualified, i will throw a tantrum if im not
(reflection-hacks/idiofy-static-value-class net.minestom.server.instance.block.Block)
(defprotocol Has-Item-stack
  (item-stack ^net.minestom.server.item.ItemStack [this]))
(defprotocol Has-Text-component
  (text-component ^net.kyori.adventure.text.TextComponent  [this]))




(extend-protocol Has-Text-component
  String
  (text-component [this] (Component/text this))) ; todo -- add markup parser


(extend-protocol Has-Block
  clojure.lang.IPersistentMap
  (block [x]
    (let [b (block (:type x))
          props (dissoc x :type)]
      (if (not (empty? props))
        (.withProperties ^Block b props)))))


(extend-protocol Has-Material
  Block
  (material [this]
    (material (keyword (clojure.string/replace (.value (.key this)) #"_" "-"))))) ; kind of a hacky fix but it works

(extend-protocol Has-Item-stack
  net.minestom.server.item.ItemStackImpl
  (item-stack [x] x)
  net.minestom.server.item.ItemStack
  (item-stack [x] x)
  net.minestom.server.item.Material
  (item-stack [x] (-> (ItemStack/builder x) .build))
  clojure.lang.Keyword
  (item-stack [x] (-> (ItemStack/builder (material x)) .build))
  clojure.lang.IPersistentMap
  (item-stack [x]
    (let [stack (ItemStack/builder (material (:material x)))]
          (and (:amount x) (.amount stack (:amount x)))
          (and (:lore x) (.lore stack (Arrays/asList (to-array (map text-component (:lore x))))))
          (and (:max-stack-size x) (.maxStackSize stack (:max-stack-size x)))
          (and (:custom-name x) (.customName stack (text-component (:custom-name x))))
          (and (:glowing x) (.glowing stack (:glowing x)))
          ;(and (:custom-model-data x) (.customModelData stack (:custom-model-data x)))
          (.build stack))))


(defn pos
  "gets a Pos object from x"
  [x]
  (point/pos x))

;; server stuff

(defn ^MinecraftServer start
  "starts the minestom server, should only be called once because minestom has one big static instance that this calls, will throw an illegal state exception if called more than once"
  ([^String ip ^Integer port]
   (.start (server/get-server) ip port)
   server/server)
  ([^Integer port]
   (start "0.0.0.0" port)))

(defn stop
  "stops the server cleanly, saving when needed and kicking players properly, note that even after using this method, you cannot call the start method to start the server again"
  []
  (MinecraftServer/stopCleanly))


;; event stuff

(defmacro listen!
  "listens for an event on `event-listener`, `event` can either be a key like :async-player-configuration, or an event class symbol.  mfn is expected to be a single argument function that is called with the event.  If mfn is a seq that creates a function[like (fn [x])], the arguments type hint meta will be set to the class, otherwise, it will remain unchanged and untypehinted "
  [event-listener event mfn]
  `(events/listen! ~event-listener ~event ~mfn))

(defmacro listen-global!
  "listens for an event on the global event listener, `event` can either be a key like :async-player-configuration, or an event class symbol.  mfn is expected to be a single argument function that is called with the event.  If mfn is a seq that creates a function[like (fn [x])], the arguments type hint meta will be set to the class, otherwise, it will remain unchanged and untypehinted "
  [event mfn]
  `(events/listen-global! ~event ~mfn))


;; instance related stuff


(defn get-instance-manager ^InstanceManager []
  (server/get-server)
  (MinecraftServer/getInstanceManager)
  )

(defn instance-container
  "creates and registers an instance container"
  (^InstanceContainer [^IChunkLoader chunk-loader]
   (.createInstanceContainer (get-instance-manager) chunk-loader))
  (^InstanceContainer []
   (.createInstanceContainer (get-instance-manager))))


(defn ^Instance get-instance [^UUID uuid]
  "gets a registered instance by uuid"
  (.getInstance (get-instance-manager) uuid))

(defn get-instances []
  "gets all instances as a hash set"
  (hash-set (.getInstances (get-instance-manager))))


(defn set-chunk-supplier
  "sets instances chunk supplier to a supplier function taking 3 args, returning container.  Supplier should return chunk"
  ^InstanceContainer [^InstanceContainer instance supplier]
  (.setChunkSupplier instance
                     (reify ChunkSupplier
                       (createChunk [this instance chunkx chunkz]
                         (supplier instance chunkx chunkz))))
  instance)

(defn get-generator
  "gets the current generator of an instance, returning nil if none is set"
  [^InstanceContainer instance]
  (.generator instance))

(defn set-generator
  "sets the genenerator on an instance, returning the instance"
  ^InstanceContainer [^InstanceContainer instance ^Generator generator]
  (.setGenerator instance generator)
  instance)



;; generation stuff



(defmacro generator
  "constructs a generator for an instance from a function.  If the function is list[like (fn [arg] )], the first argument will be type hinted with `GenerationUnit`.  if not, the function will remain as is"
  [mfn]
  `(reify Generator
     (~'generate [this# unit#]
      (~(reflection-hacks/fn-with-accepting-type mfn GenerationUnit) unit#))))



(defn unit-modifier
  "gets the `Modifier` object from a generation unit"
  ^UnitModifier [^GenerationUnit unit]
  (.modifier unit))




(defn modifier-set-relative
  "sets relative block at x y z, returning modifier"
  ^UnitModifier [^UnitModifier unit-modifier x y z fill-block]
  (.setRelative unit-modifier (int x) (int y) (int z) (block fill-block))
  unit-modifier)

;; player utilities

(defn set-game-mode
  "sets a players gamemode, returning the player, taking a keyword with the gamemode"
  ^Player [^Player p gamemode]
  (.setGameMode p ^GameMode
                (case gamemode
                  :survival GameMode/SURVIVAL
                  :creative GameMode/CREATIVE
                  :spectator GameMode/SPECTATOR
                  :adventure GameMode/ADVENTURE)))

(defn give-player-items [^Player p & items]
  (doseq [i items]
    (.addItemStack (.getInventory p) ^ItemStack (item-stack i))))

                                        ; utils


(defn item-stack->map [item]
  (let [istack ^ItemStack (item-stack item)
        text (filterv #(not (nil? %))
                      (map #(if (instance? TextComponent %)
                              (.content ^TextComponent %)
                              nil) (ItemStack/textComponents istack)))
        item {:material (keyword (clojure.string/replace (.value (.key (.material istack))) #"_" "-"))}
        item (if (not (empty? text))
               (assoc item
                      :custom-name (last text)
                      :lore (vec (drop-last text)))
               item)
        item (if (not= (.amount istack) 1)
               (assoc item :amount (.amount istack))
               item)
        item (if (= (count (keys item)) 1)
               (:material item)
               item)]
    item))

(ns stomtrooper.demo.core
  (:require [stomtrooper.core :as st])
  (:import [net.minestom.server.instance LightingChunk]))

(defonce world
  (-> (st/instance-container)
      (st/set-generator
                  (st/generator
                   (fn [unit]
                     (-> (st/unit-modifier unit)
                         (st/modifier-set-relative 0 0 0 :dirt)
                         (st/modifier-set-relative 0 2 0 :dirt)
                         (st/modifier-set-relative 0 4 0 :dirt)))))
      (st/set-chunk-supplier
       #(LightingChunk. % %2 %3))))





(defn -main [& args]
  (st/listen-global! :async-player-configuration
                     (fn [e]
                       (.setSpawningInstance e world)))
  (st/start 25565))

(ns stomtrooper.events
  (:require [stomtrooper.server]
            [lambdaisland.classpath :as cp]
            [stomtrooper.reflection-hacks :as reflection-hacks]
            [clojure.string :as str]
            [clojure.reflect :as reflect])
  (:import [net.minestom.server.event GlobalEventHandler EventHandler]
           [net.minestom.server MinecraftServer]))




(defn find-event-classes []
  (cp/find-resources #".*minestom.*Event\.class"))

(def event-classes
  (let [classes (find-event-classes)
        classes (if (empty? classes)
                  (find-event-classes)
                  classes)]
    (map #(-> % (str/replace #"/" ".") (str/replace #".class$" ""))
         classes)))

(def events
  (into {}
        (for [i event-classes]
          [(keyword (reflection-hacks/munge-jstr i)) (Class/forName i)])))

(defmacro listen-global! [event mfn]
  
  (let [e (cond
            (keyword? event)
            (symbol (reflect/typename (get events event)))
            (symbol? event)
            event)
        fun (reflection-hacks/fn-with-accepting-type mfn e)]
    `(.addListener ^GlobalEventHandler (MinecraftServer/getGlobalEventHandler) ~e
                   (reify java.util.function.Consumer
                     (accept [this# arg#] 
                       (~fun arg#))))))

(defmacro listen! [event-listener event mfn]
  (let [e (cond
            (keyword? event)
            (symbol (reflect/typename (get events event)))
            (symbol? event)
            event)
        fun (reflection-hacks/fn-with-accepting-type mfn e)]
    `(.addListener (.eventNode ~(with-meta event-listener {:tag `EventHandler})) ~e
                   (reify java.util.function.Consumer
                     (accept [this# arg#] 
                       (~fun arg#))))))

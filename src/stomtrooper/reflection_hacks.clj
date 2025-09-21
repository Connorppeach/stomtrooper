(ns stomtrooper.reflection-hacks
  (:require [lambdaisland.classpath :as cp]
            [clojure.reflect :as reflect]
            [clojure.string :as str])
  (:import [java.lang.reflect Field]))

(set! *warn-on-reflection* true)

(defn munge-jstr [s]
  (-> (str s)
      (str/replace #".*\." "")
      (str/replace #"_" "-")
      (str/replace #"Event$" "")
      (str/replace #"([a-z])([A-Z])" (fn [[_ a A]]
                                       (str a "-" A)))
      (str/lower-case)))

(defn fn-with-accepting-type [mfn class]
  "if a seq, type hints the first argument with class, else, returns the value unchanged"
  (if (seq? mfn)
    (-> (into [] mfn) (update-in [1 0] with-meta {:tag class}) seq)
    mfn))

(defn static-fields [^Class c]
  "gets the static fields of a class"
  (into {}
        (for [f (filter #(bit-and java.lang.reflect.Modifier/STATIC java.lang.reflect.Modifier/PUBLIC (.getModifiers ^Field %))
                        ^Field (.getFields c))]
          [(keyword (munge-jstr (.getName ^Field f)))
           (.get (doto ^Field f (.setAccessible true)) nil)])))


(defmacro idiofy-static-value-class [^Class c]
  "\"idiofys\" a static enum-like class(like the blocks class in minestom)"
  (let [munged-name (munge-jstr c)
        getfn (symbol munged-name)
        keyreg-name (symbol (str "-" munged-name))
        protocol-name (symbol (str "Has-" (clojure.string/capitalize munged-name)))]
    `(do (def ~keyreg-name (static-fields ~c))
         (defprotocol ~protocol-name
           (~getfn ~(with-meta '[this] {:tag (symbol (reflect/typename c))})))
         (extend-protocol ~protocol-name
           ~c
           (~getfn [this#] this#)
           clojure.lang.Keyword
           (~getfn [this#] (get ~keyreg-name this#))))))



(ns stomtrooper.point
  (:import [net.minestom.server.coordinate Point Pos]))

(defprotocol Has-Pos
  (pos ^Pos [this] "gets a `Pos` object from this"))

(extend-protocol Has-Pos
  Pos 
  (pos ^Pos [this] this)
  Point
  (pos ^Pos [this] (Pos. this))
  clojure.lang.IPersistentVector
  (pos ^Pos [this]
    (if (<= (count this) 3)
      (Pos. (double (get this 0)) (double (get this 1)) (double (get this 2)))
      (Pos. (double (get this 0)) (double (get this 1)) (double (get this 2)) (float (get this 3)) (float (get this 4)))))
  clojure.lang.IPersistentMap
  (pos ^Pos [this]
    (Pos. (:x this) (:y this) (:z this) (or (:yaw this) 0) (or (:pitch this) 0))))



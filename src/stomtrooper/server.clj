(ns stomtrooper.server
  (:import [net.minestom.server MinecraftServer]))

(def server (atom nil))

(defn init! []
  (reset! server (MinecraftServer/init)))

(defn ^MinecraftServer get-server []
  (if (nil? @server)
    (init!)
    @server))


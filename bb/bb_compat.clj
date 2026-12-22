(ns bb-compat
  "Every namespace under src loads in babashka, except those that need
   atlas.datalog (datascript), which only run on the JVM."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as str]))

(def jvm-only
  '{atlas.review.decorate     "requires atlas.datalog (datascript)"
    atlas.review.env          "requires atlas.datalog (datascript)"
    atlas.review.reach-review "requires atlas.datalog (datascript)"
    atlas.review.risk         "requires atlas.datalog (datascript)"
    atlas.review.server       "requires atlas.datalog (datascript)"})

(defn- ns-of [f]
  (-> (str (fs/relativize "src" f))
      (str/replace #"\.clj$" "")
      (str/replace "/" ".")
      (str/replace "_" "-")
      symbol))

(defn- loads? [ns-sym]
  (zero? (:exit (p/shell {:continue true :out :string :err :string}
                         "bb" "-e" (str "(require '" ns-sym ")")))))

(defn -main [& _]
  (let [nss (sort (map ns-of (fs/glob "src" "**.clj")))
        results (pmap (fn [n] [n (loads? n)]) nss)
        broken (for [[n ok?] results :when (and (not ok?) (not (jvm-only n)))] n)
        stale (for [[n ok?] results :when (and ok? (jvm-only n))] n)]
    (doseq [n broken] (println "FAIL does not load in bb:" n))
    (doseq [n stale] (println "STALE listed JVM-only but loads:" n))
    (println (count nss) "namespaces," (count jvm-only) "JVM-only," (count broken) "failing")
    (System/exit (if (or (seq broken) (seq stale)) 1 0))))

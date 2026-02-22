(ns archiver.core
  (:require [hato.client :as http]
            [clojure.string :as str])
  (:import [java.io File])
  (:gen-class))

;;; ---------------------------------------------------------------------------
;;; Config

(def api-base "https://api.twitter.com/2/tweets")

(def tweet-fields "created_at,author_id,referenced_tweets,text")

(def expansions "author_id,referenced_tweets.id,referenced_tweets.id.author_id")

(def user-fields "username,name")

;;; ---------------------------------------------------------------------------
;;; URL / ID helpers

(defn extract-tweet-id
  "Extract the numeric tweet ID from an X/Twitter status URL."
  [url]
  (-> url
      (str/split #"/")
      last
      (str/split #"\?")
      first))

;;; ---------------------------------------------------------------------------
;;; API

(defn fetch-tweet
  "Fetch a single tweet by ID via X API v2. Returns the parsed response body.
   Exits with an error message on HTTP errors."
  [id bearer-token]
  (let [resp (http/get (str api-base "/" id)
                       {:as           :json
                        :coerce       :always
                        :query-params {:tweet.fields tweet-fields
                                       :expansions   expansions
                                       :user.fields  user-fields}
                        :headers      {"Authorization" (str "Bearer " bearer-token)}
                        :throw-exceptions? false})]
    (case (int (:status resp))
      200 (:body resp)
      404 (do (binding [*out* *err*]
                (println (str "Tweet not found: " id)))
              (System/exit 1))
      429 (do (binding [*out* *err*]
                (let [reset (get-in resp [:headers "x-rate-limit-reset"])]
                  (println (str "Rate limit hit. Resets at Unix time: " reset))))
              (System/exit 1))
      (do (binding [*out* *err*]
            (println (str "HTTP error " (:status resp) ": " (:body resp))))
          (System/exit 1)))))

;;; ---------------------------------------------------------------------------
;;; Thread walking

(defn find-replied-to-id
  "Return the ID of the tweet this tweet replies to, or nil if it is a root."
  [tweet]
  (->> (get-in tweet [:data :referenced_tweets])
       (filter #(= (:type %) "replied_to"))
       first
       :id))

(defn resolve-author
  "Find the user map for the given author-id in the includes block."
  [includes author-id]
  (->> (get includes :users)
       (filter #(= (:id %) author-id))
       first))

(defn collect-thread
  "Walk backward from tail-id, collecting {:tweet … :author …} maps.
   Returns the thread in chronological order (root first)."
  [tail-id bearer-token]
  (loop [id     tail-id
         result []]
    (let [body    (fetch-tweet id bearer-token)
          tweet   (:data body)
          author  (resolve-author (:includes body) (:author_id tweet))
          entry   {:tweet tweet :author author}
          next-id (find-replied-to-id tweet)]
      (if next-id
        (recur next-id (conj result entry))
        (reverse (conj result entry))))))

;;; ---------------------------------------------------------------------------
;;; Markdown rendering

(defn render-tweet
  "Render a single tweet entry as a markdown block."
  [{:keys [tweet author]}]
  (str "**@" (:username author) "** · " (:created_at tweet) "\n\n"
       (:text tweet) "\n\n---"))

(defn render-markdown
  "Assemble the full markdown document for a thread."
  [thread url]
  (let [root-author (get-in (first thread) [:author :username])
        header      (str "# Thread by @" root-author "\n\n"
                         "_Archived from " url "_\n\n"
                         "---")]
    (str/join "\n\n" (cons header (map render-tweet thread)))))

;;; ---------------------------------------------------------------------------
;;; Output path

(defn output-filename
  "Build the output path: conversations/YYYY-MM-DD_@handle_ROOTID.md
   relative to the repo root (two levels up from tools/conversation-archiver/)."
  [root-entry]
  (let [root-tweet  (:tweet root-entry)
        root-author (get-in root-entry [:author :username])
        root-id     (:id root-tweet)
        date        (subs (:created_at root-tweet) 0 10)  ; "YYYY-MM-DD"
        filename    (str date "_@" root-author "_" root-id ".md")
        repo-root   (-> (File. (System/getProperty "user.dir"))
                        .getParentFile
                        .getParentFile)]
    (str (.getPath repo-root) "/conversations/" filename)))

;;; ---------------------------------------------------------------------------
;;; Entry point

(defn -main [& args]
  (when (not= (count args) 1)
    (binding [*out* *err*]
      (println "Usage: clojure -M -m archiver.core <tweet-url>"))
    (System/exit 1))

  (let [bearer-token (System/getenv "X_BEARER_TOKEN")]
    (when (or (nil? bearer-token) (str/blank? bearer-token))
      (binding [*out* *err*]
        (println "Error: X_BEARER_TOKEN environment variable is not set."))
      (System/exit 1))

    (let [url     (first args)
          tail-id (extract-tweet-id url)
          _       (println (str "Fetching thread from tail tweet: " tail-id))
          thread  (collect-thread tail-id bearer-token)
          md      (render-markdown thread url)
          outfile (output-filename (first thread))]
      (spit outfile md)
      (println (str "Written: " outfile)))))

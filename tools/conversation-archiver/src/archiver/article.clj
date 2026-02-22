(ns archiver.article
  (:require [hato.client :as http]
            [cheshire.core :as json]
            [clojure.string :as str]
            [archiver.core :refer [resolve-author tweet-date]])
  (:import [java.io File])
  (:gen-class))

;;; ---------------------------------------------------------------------------
;;; Config

(def tweets-api "https://api.twitter.com/2/tweets")

(def tweet-fields "created_at,author_id,text,article")

(def expansions "author_id")

(def user-fields "username,name")

;;; ---------------------------------------------------------------------------
;;; URL / ID helpers

(defn extract-article-id
  "Extract the numeric article ID from an X article URL."
  [url]
  (-> url
      (str/split #"/")
      last
      (str/split #"\?")
      first))

;;; ---------------------------------------------------------------------------
;;; API

(defn fetch-stub-tweet
  "Fetch the article stub tweet by ID. Returns the parsed API response body.
   Exits on HTTP errors."
  [id bearer-token]
  (let [resp (http/get (str tweets-api "/" id)
                       {:as           :string
                        :query-params {"tweet.fields" tweet-fields
                                       "expansions"   expansions
                                       "user.fields"  user-fields}
                        :headers      {"Authorization" (str "Bearer " bearer-token)}
                        :throw-exceptions? false})
        body (json/parse-string (:body resp) true)]
    (case (int (:status resp))
      200 (if (:data body)
            body
            (do (binding [*out* *err*]
                  (println (str "Article not found or inaccessible: " id))
                  (println (str "  " (get-in body [:errors 0 :detail]))))
                (System/exit 1)))
      404 (do (binding [*out* *err*]
                (println (str "Article not found: " id)))
              (System/exit 1))
      429 (do (binding [*out* *err*]
                (let [reset (get-in resp [:headers "x-rate-limit-reset"])]
                  (println (str "Rate limit hit. Resets at Unix time: " reset))))
              (System/exit 1))
      (do (binding [*out* *err*]
            (println (str "HTTP error " (:status resp) ": " (:body resp))))
          (System/exit 1)))))

;;; ---------------------------------------------------------------------------
;;; Markdown rendering

(defn render-article
  "Assemble the markdown document for an article stub."
  [stub url]
  (let [tweet  (:data stub)
        author (resolve-author (:includes stub) (:author_id tweet))
        handle (:username author)
        title  (get-in stub [:data :article :title] "(no title)")
        date   (or (:created_at tweet) (tweet-date tweet))]
    (str "# " title "\n\n"
         "**@" handle "** · " date "\n\n"
         "_Archived from " url "_")))

;;; ---------------------------------------------------------------------------
;;; Output path

(defn output-filename
  "Build the output path: articles/YYYY-MM-DD_@handle_ARTICLEID.md
   relative to the repo root (two levels up from tools/conversation-archiver/)."
  [stub article-id]
  (let [tweet        (:data stub)
        author       (resolve-author (:includes stub) (:author_id tweet))
        handle       (:username author)
        date         (tweet-date tweet)
        filename     (str date "_@" handle "_" article-id ".md")
        repo-root    (-> (File. (System/getProperty "user.dir"))
                         .getParentFile
                         .getParentFile)
        articles-dir (str (.getPath repo-root) "/articles")]
    (.mkdirs (File. articles-dir))
    (str articles-dir "/" filename)))

;;; ---------------------------------------------------------------------------
;;; Entry point

(defn -main [& args]
  (when (not= (count args) 1)
    (binding [*out* *err*]
      (println "Usage: clojure -M -m archiver.article <article-url>"))
    (System/exit 1))

  (let [bearer-token (System/getenv "X_BEARER_TOKEN")]
    (when (or (nil? bearer-token) (str/blank? bearer-token))
      (binding [*out* *err*]
        (println "Error: X_BEARER_TOKEN environment variable is not set."))
      (System/exit 1))

    (let [url        (first args)
          article-id (extract-article-id url)
          _          (println (str "Fetching article: " article-id))
          stub       (fetch-stub-tweet article-id bearer-token)
          md         (render-article stub url)
          outfile    (output-filename stub article-id)]
      (spit outfile md)
      (println (str "Written: " outfile)))))

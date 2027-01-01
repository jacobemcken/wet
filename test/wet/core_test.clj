(ns wet.core-test
  (:require [clojure.test :refer [are deftest is testing]]
            [wet.core :as core]
            [wet.impl.parser :as parser]
            [wet.test-utils :refer [render]]))

(deftest parser-test
  (testing "bare template"
    (is (= "Hello world!" (render "Hello world!"))))

  (testing "assignment"
    (are [expected template]
      (= expected (render template {:params {"foo" 42}}))
      "Hello world!" (str "{% assign bar = 'world' %}"
                          "Hello {{ bar }}!")
      "Hello world!" (str "{% capture bar %}"
                          "world"
                          "{% endcapture %}"
                          "Hello {{ bar }}!")
      "-1 42 0 1 42" (str "{% decrement foo %} "
                          "{{ foo }} "
                          "{% increment foo %} "
                          "{% increment foo %} "
                          "{{ foo }}")
      "5! = 120" (str "{% assign r = 1 %}"
                      "{% assign n = 5 %}"
                      "{% for i in (2..n) %}"
                      "{% assign r = r | times: i %}"
                      "{% endfor %}"
                      "{{ n }}! = {{ r }}")))

  (testing "objects"
    (are [expected template]
      (= expected (render template {:params {"x" "world" "y" 42}}))
      "Hello world!" "Hello {{ x }}!"
      "Hello WORLD!" "Hello {{ x | upcase }}!"
      "The meaning of Liquid is 42." "The meaning of Liquid is {{ y }}."
      "5" "{{ x.size }}"
      "long" "{% if x.size > 4 %}long{% else %}short{% endif %}")

    (are [expected template]
      (= expected (render template
                          {:params {:x [:some-data
                                        {:friends [{:name "Monica"}
                                                   {:name "Ross"}]}]
                                    :attr :name
                                    :n 1}}))
      "MONICA" "{{ x.last['friends'].first['name'] | upcase }}"
      "Ro" "{{ x[1]['friends'][n][attr] | remove: 's' }}"))

  (testing "control flow"
    (are [expected template]
      (= expected (render template {:params {"a" 42
                                             "b" false
                                             "c" 23
                                             "d" [4 8 15 16]}}))
      "ok" (str "{% if a %}"
                "ok"
                "{% else %}"
                "not ok"
                "{% endif %}")
      "ok" (str "{% if a < 15 %}"
                "not ok"
                "{% else %}"
                "ok"
                "{% endif %}")
      "ok" (str "{% if b %}"
                "not ok"
                "{% elsif a == 43 or z %}"
                "not ok"
                "{% elsif a < 100 and a > c and d contains 4 %}"
                "ok"
                "{% endif %}")
      "ok" (str "{% unless b %}"
                "ok"
                "{% endunless %}")
      "ok" (str "{% case a %}"
                "{% when 41 %}"
                "not ok"
                "{% when 42 %}"
                "ok"
                "{% endcase %}")
      "ok" (str "{% if \"\" == empty %}"
                "ok"
                "{% else %}"
                "not ok"
                "{% endif %}")
      ;; split in Ruby works differently, this workaround creates an empty collection
      ;; map: "non-existing" removes the empty string inside col
      "ok" (str "{% assign coll = \"\" | split: \",\" | map: \"non-existing\" %}"
                "{% if coll == empty %}"
                "ok"
                "{% else %}"
                "not ok"
                "{% endif %}")

      ;; whitespace before the first "when" is never rendered
      "\n  ok\n" (str "{% case a %}\n"
                      "  {% when 42 %}\n"
                      "  ok\n"
                      "{% endcase %}")
      "ok" (str "{% case a %}\n"
                "  {%- when 42 -%}\n"
                "  ok\n"
                "{%- endcase %}")
      "a = 52" (str "{% case a %}"
                    "{% when 41 %}"
                    "not ok"
                    "{% else %}"
                    "a = {{ a | plus: 10 }}"
                    "{% endcase %}")))

  (testing "iteration"
    (are [expected template]
      (= expected (render template {:params {"xs" (range 1 6)
                                             "friends" ["Chandler"
                                                        "Joey"
                                                        "Monica"
                                                        "Phoebe"
                                                        "Rachel"
                                                        "Ross"]}}))
      "12345" (str "{% for x in xs %}"
                   "{{ x }}"
                   "{% endfor %}")
      "12345" (str "{% for x in (1..5) %}"
                   "{{ x }}"
                   "{% endfor %}")
      "54321" (str "{% for x in (5..1) %}"
                   "{{ x }}"
                   "{% endfor %}")
      "Chandler Joey Monica " (str "{% for f in friends %}"
                                   "{% if f == \"Phoebe\"%}"
                                   "{% break %}"
                                   "{% endif %}"
                                   "{{ f }} "
                                   "{% endfor %}")
      "Chandler Monica Phoebe Ross " (str "{% for f in friends %}"
                                          "{% if f == \"Joey\" or f == \"Rachel\" %}"
                                          "{% continue %}"
                                          "{% endif %}"
                                          "{{ f }} "
                                          "{% endfor %}"))

    (testing "forloop"
      (letfn [(->template [var]
                (str "{% for i in " var " %}"
                     "| {{ i }} | {{ forloop.length }} "
                     "{{ forloop.first }} {{ forloop.last }} "
                     "{{ forloop.index }} {{ forloop.index0 }} "
                     "{{ forloop.rindex }} {{ forloop.rindex0 }} "
                     "{% endfor %}"))]
        (are [var expected]
          (= expected (render (->template var)
                              {:params {"xs" ["a" "b" "c"] "ys" ["d"]}}))
          "xs" "| a | 3 true false 1 0 3 2 | b | 3 false false 2 1 2 1 | c | 3 false true 3 2 1 0 "
          "ys" "| d | 1 true true 1 0 1 0 "
          "empty" ""))))

  (testing "raw"
    (are [expected template]
      (= expected (render template {:params {:greeting "Hello" :who "World"}}))
      "Hello {{ x }}" (str "{{ greeting }} "
                           "{% raw %}"
                           "{{ x }}"
                           "{% endraw %}")))

  (testing "whitespace control" ; https://shopify.github.io/liquid/basics/whitespace/
    (are [expected template]
      (= expected (render template {:params {"x" "X"
                                             "padded" " P "
                                             "n" 42
                                             "xs" [1 2]
                                             "yes" true
                                             "no" false}}))
      ;; objects
      "a X b" "a {{ x }} b"
      "aX b" "a \n\n {{- x }} b"
      "a Xb" "a {{ x -}} \n\n b"
      "aXb" "a {{- x -}} b"
      "aXb" "a {{-x-}} b"
      "a -1" "a {{ -1 }}"

      ;; only template text is trimmed, never values
      " P X" "{{ padded }} {{- x }}"
      "X P " "{{ x -}} {{ padded }}"
      "X42" "{{ x -}} {{ n }}"

      ;; tags without a body
      "a b" "a \n{%- assign y = 1 %} b"
      "a b" "a {% assign y = 1 -%}\n\n b"

      ;; tags with a body
      " a  b" " {%- if yes %} a {% endif %} b"
      "a  b" "{% if yes -%} a {% endif %} b"
      " a b" "{% if yes %} a {%- endif %} b"
      " a b" "{% if yes %} a {% endif -%} b"
      "1a2" "1 {%- if yes -%} a {%- endif -%} 2"
      "1a2" "1 {%- if yes-%} a {%- endif-%} 2"
      "1b2" "1 {%- if no -%} a {%- else -%} b {%- endif -%} 2"
      "1b2" "1 {%- if no -%} a {%- elsif yes -%} b {%- endif -%} 2"
      "1a2" "1 {%- unless no -%} a {%- endunless -%} 2"
      "1a2" "1 {%- case n -%}\n{%- when 42 -%} a {%- endcase -%} 2"
      "12" "{% for i in xs -%} {{ i }} {%- endfor %}"
      "123" "{% for i in (1..3) -%} {{ i }} {%- endfor %}"
      "21" "{% for i in xs reversed -%} {{ i }} {%- endfor %}"
      "[a]" "{% capture c -%} a {%- endcapture %}[{{ c }}]"
      "ab" "a {%- comment -%} hidden {%- endcomment -%} b"

      ;; the body of raw is left as is
      "a{{ x }}b" "a {%- raw %}{{ x }}{% endraw -%} b"
      "a {{- x -}} b" "{% raw %}a {{- x -}} b{% endraw %}"
      "1 a 2" "1 {%- raw -%} a {%- endraw -%} 2"))

  (testing "parse error position after whitespace control"
    (is (= {:wet.error/line 5 :wet.error/column 4}
           (try
             (core/parse "a\n\n{%- assign y = 1 -%}\n\n{{ | }}")
             (catch clojure.lang.ExceptionInfo e
               (select-keys (ex-data e) [:wet.error/line :wet.error/column]))))))

  (testing "comments" ; https://shopify.github.io/liquid/tags/template/#comment
    (is (= "\n\nAnything you put between  tags\nis turned into a comment."
           (render (str "{% assign verb = \"turned\" %}\n"
                        "{% comment %}\n"
                        "{% assign verb = \"converted\" %}\n"
                        "{% endcomment %}\n"
                        "Anything you put between {% comment %} and {% endcomment %} tags\n"
                        "is {{ verb }} into a comment.")
                   {:params {}}))))

  (testing "render"
    (is (= "Hello World!"
           (render "{{ greeting }} {% render \"x.html\" %}!"
                   {:params {:greeting "Hello" :who "World"}
                    :templates {"x.html" (core/parse "{{ who }}")}})))

    ;; Code within rendered template should not have access to assigned variables
    (is (= "World! No one"
           (render "{% assign who = \"World\" %}{{ who }}!{% render \"x.html\" %}"
                   {:params {}
                    :templates {"x.html" (core/parse "{{ who }} No one")}})))

    ;; Notice how `foo` is being is being replaced by the template parameter
    (is (= "\napples/oranges"
           (render (str "{% assign my_variable = \"apples\" %}\n"
                        "{% render \"x.html\", foo: my_variable, my_variable: \"oranges\" %}")
                   {:params {:foo "bananas"}
                    :templates {"x.html" (core/parse "{{ foo }}/{{ my_variable }}")}}))))

  (testing "template analysis"
    (are [template expected]
      (->> template
           (parser/parse-and-transform)
           (parser/analyse)
           ((juxt :core-filters :custom-filters :lookups))
           (= expected))
      "Plain text"
      [#{} #{} #{}]

      "Hello {{ name | capitalize | my_filter }}"
      [#{"capitalize"} #{"my_filter"} #{"name"}]

      (str "{% for i in (x..y) %}"
           "{{ i | plus: 10 }}"
           "{% endfor %}")
      [#{"plus"} #{} #{"i" "x" "y"}])))

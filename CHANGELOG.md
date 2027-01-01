# Changelog

This software uses [BreakVer](https://www.taoensso.com/break-versioning) (~~not SemVer~~),
which is a bit more pragmatic.
TLDR; Always check the `CHANGELOG`
when either the major or minor version number changes,
otherwise you are probably safe to update.


## 0.4.1 (2027-01-01)

* Fix `split: " "`, which now splits on any run of whitespace like Ruby does


## 0.4.0 (2027-01-01)

* Add support for whitespace control (`{{-`, `-}}`, `{%-` and `-%}`).
  ClojureScript now requires a JavaScript engine that supports regex lookbehind,
  so older browsers, like Safari before version 16.4 (2023), are not supported.
* Fix `.size` on strings, which returned nothing
* Fix parse error on whitespace between `case` and the first `when`
* Upgrade Instaparse to 1.5.2, so wet works in Babashka without `instaparse-bb`


## 0.3.1 (2025-03-22)

* Add support for `java.time.Instant` for `date` filters


## 0.3.0 (2025-03-13)

* Add support for 'EmptyDrop' objects when asserting
* Add support for "comment" tag
* Add support for "render" tag with params


## 0.2.1 (2025-01-02)

Only released to have a common reference point (code)
with `com.flocktory/wet 0.2.1` (Aug 2018).

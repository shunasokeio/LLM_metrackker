(function () {
  var key = "recruit-lang";

  function apply(lang) {
    document.documentElement.lang = lang;
    try { localStorage.setItem(key, lang); } catch (e) {}
    var titles = document.documentElement.dataset;
    var title = lang === "ja" ? titles.titleJa : titles.titleEn;
    if (title) document.title = title;
    document.querySelectorAll("[data-set-lang]").forEach(function (btn) {
      btn.setAttribute("aria-pressed", btn.getAttribute("data-set-lang") === lang ? "true" : "false");
    });
  }

  document.querySelectorAll("[data-set-lang]").forEach(function (btn) {
    btn.addEventListener("click", function () {
      apply(btn.getAttribute("data-set-lang"));
    });
  });

  apply(document.documentElement.lang === "ja" ? "ja" : "en");
})();

// sphinxcontrib-mermaid stretches every diagram to the column width; draw each at its own size instead.
(() => {
  const size = () => {
    for (const svg of document.querySelectorAll("pre.mermaid > svg:not([data-sized])")) {
      if (svg.closest(".mermaid-fullscreen-modal")) continue;
      svg.dataset.sized = "1";
      svg.style.setProperty("width", svg.viewBox.baseVal.width + "px", "important");
    }
  };
  size();
  new MutationObserver(size).observe(document.documentElement, { childList: true, subtree: true });
})();

"""Sphinx configuration for the documentation site (MyST Markdown, Read the Docs theme)."""
import os
import posixpath
import re

from docutils import nodes
from sphinx.util import logging

project = "Navifly OD9 and JCAC10003 head units"
author = "navifly-od9 contributors"
copyright = "documentation CC0 1.0, code MIT"
language = "en"

REPO = "https://github.com/ndoo/navifly-od9"
BRANCH = os.environ.get("DOCS_BRANCH", "main")
html_baseurl = "https://ndoo.github.io/navifly-od9/"

extensions = [
    "myst_parser",
    "sphinxcontrib.mermaid",
    "sphinx_sitemap",
    "sphinxext.opengraph",
]

root_doc = "index"
exclude_patterns = ["_build", "requirements.txt"]
source_suffix = {".md": "markdown"}

myst_heading_anchors = 3
myst_fence_as_directive = ["mermaid"]
mermaid_height = "auto"
# The theme has no dark mode, so diagrams keep the light theme whatever the OS setting.
mermaid_dark_theme = "default"
mermaid_d3_zoom = False
_DIAGRAM_FONT = '"Raveo", -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif'
mermaid_init_config = {
    "startOnLoad": False,
    "fontFamily": _DIAGRAM_FONT,
    "themeVariables": {"fontFamily": _DIAGRAM_FONT},
}
myst_enable_extensions = ["colon_fence", "deflist"]
suppress_warnings = ["myst.header"]

html_theme = "sphinx_rtd_theme"
html_title = "Navifly OD9 / JCAC10003 docs"
html_static_path = ["_static"]
html_js_files = ["mermaid-size.js"]
html_css_files = [
    ("https://cdn.jsdelivr.net/npm/@fontsource/raveo@5.2.2/" + name + ".css",
     {"integrity": sri, "crossorigin": "anonymous"})
    for name, sri in [
        ("400", "sha384-VQgiOBGFLfqfrPP42+id1o7Z7i3JfJDktoCw8zrFQC2PudZ+CsWk7DRZQYBE5yiX"),
        ("400-italic", "sha384-xJlOFlIGkOgZ/YAPb9Egu7qFFUxgoUlXSOziOUXVsl15+GVac5v/7I3qIM45a7Ea"),
        ("600", "sha384-c1ipZPKEww9BjzFh/jiXe17gHvljA+4oulcAIOn26KJU1/ArEoOZEL9ggEyZEIky"),
        ("700", "sha384-fHIXTGF6nUgyR8Zv/H9fDGRWI0pCICGy4QYa40oNS4yKkJZoccwECCVnqOPRTsD8"),
    ]
] + ["custom.css"]
templates_path = ["_templates"]
html_show_sourcelink = False
html_context = {
    "display_github": True,
    "github_user": "ndoo",
    "github_repo": "navifly-od9",
    "github_version": BRANCH,
    "conf_py_path": "/docs/",
}
html_theme_options = {"navigation_depth": 3, "collapse_navigation": False}

sitemap_url_scheme = "{link}"
ogp_site_url = html_baseurl
ogp_site_name = "Navifly OD9 / JCAC10003 docs"
ogp_enable_meta_description = False
ogp_social_cards = {"enable": False}

# Search Console ownership check; set the token in the workflow when there is one.
google_site_verification = os.environ.get("GOOGLE_SITE_VERIFICATION", "")

# The navigation lives here so that the Markdown pages stay readable on GitHub.
NAV = {
    "index": [
        ("Start here", ["start/identify", "start/before-you-flash", "start/build-environment", "start/glossary"]),
        ("In the car", ["features/index"]),
        ("Guides", ["guides/dumping", "guides/updating", "guides/repacking", "guides/recovering"]),
        ("Modifications", ["modifications/index"]),
        ("Hardware", ["hardware/overview", "hardware/parts", "hardware/wiring", "hardware/display", "hardware/audio",
                      "hardware/radio"]),
        ("Software", ["software/overview", "software/partitions-and-boot", "software/config-files",
                      "software/firmware-builds", "software/update-mechanism", "software/packages",
                      "software/audio", "software/wifi", "software/projection", "software/boot-time", "software/quick-boot",
                      "software/keys-and-passwords"]),
        ("More", ["related-projects"]),
    ],
    "features/index": [
        (None, ["navigation", "fm-radio", "reverse-camera", "can-and-steering-wheel", "sound",
                "carplay-android-auto", "wifi-bluetooth", "screen", "ignition"]),
    ],
    "modifications/index": [
        (None, ["recovery-nowipe", "debloat-optimize", "panel-60hz", "play-services-loop", "boot-job",
                "wifi-country-picker", "dsp/index"]),
    ],
    "modifications/dsp/index": [(None, ["calibration", "phase", "volume-scale", "internals"])],
}

# Confidence tags: pages write **[OD9]**; the build turns each into a link to the legend.
TAGS = {
    "OD9": "Confirmed on an OD9, including what the tested unit showed over ADB",
    "JC": "Read from JCAC10003 firmware, apps or dumps, or reported for JCAC10003 units",
    "AC": "General AutoChips AC8227L fact, not verified on this board",
    "DS": "From a chip datasheet",
    "code": "Read from the vendor's apps and libraries, with the code path not exercised on a unit",
    "src": "Behaviour of this repository's own code, read from its source",
    "?": "Reported, inferred or unverified",
}
TAG = re.compile(r"\*\*\[([^\]\[]+)\]\*\*")
BARE_TAG = re.compile(r"\[(?:%s)\](?![(\[])" % "|".join(map(re.escape, TAGS)))
CODE_SPAN = re.compile(r"(`+[^`]*`+)")
log = logging.getLogger(__name__)

LINK = re.compile(r"\]\(([^)\s]+)\)")


def _outside_links(docname, text, srcdir):
    """Point links to repository files outside docs/ at GitHub."""
    def rep(m):
        target = m.group(1)
        if re.match(r"[a-z]+:", target) or target.startswith("#"):
            return m.group(0)
        path, _, anchor = target.partition("#")
        full = posixpath.normpath(posixpath.join(posixpath.dirname(docname), path))
        if not full.startswith("../"):
            return m.group(0)
        repo_path = full[3:]
        kind = "tree" if os.path.isdir(os.path.join(srcdir, full)) else "blob"
        return f"]({REPO}/{kind}/{BRANCH}/{repo_path}{'#' + anchor if anchor else ''})"
    return LINK.sub(rep, text)


def _tags(docname, text):
    """Turn **[tag]** outside code into the conf role; an unknown tag is a build warning."""
    def rep(m):
        if m.group(1) not in TAGS:
            log.warning("unknown confidence tag [%s]", m.group(1), location=docname)
            return m.group(0)
        return "{conf}`" + m.group(1) + "`"
    out, fenced = [], False
    for line in text.split("\n"):
        if line.lstrip().startswith("```"):
            fenced = not fenced
        elif not fenced:
            parts = CODE_SPAN.split(line)
            line = "".join(p if i % 2 else TAG.sub(rep, p) for i, p in enumerate(parts))
            if any(BARE_TAG.search(TAG.sub("", p)) for p in parts[::2]):
                log.warning("confidence tag without ** in: %s", line[:60], location=docname)
        out.append(line)
    return "\n".join(out)


def _conf_role(name, rawtext, text, lineno, inliner, options=None, content=None):
    env = inliner.document.settings.env
    uri = env.app.builder.get_relative_uri(env.docname, "index") + "#confidence-tags"
    slug = "unverified" if text == "?" else text.lower()
    node = nodes.reference(rawtext, text, refuri=uri, reftitle=TAGS[text],
                           classes=["conf-tag", "conf-" + slug])
    return [node], []


def _source_read(app, docname, source):
    text = _tags(docname, _outside_links(docname, source[0], app.srcdir))
    for caption, pages in NAV.get(docname, []):
        cap = f":caption: {caption}\n" if caption else ""
        text += "\n\n```{toctree}\n:hidden:\n" + cap + "\n" + "\n".join(pages) + "\n```\n"
    source[0] = text


def _page_context(app, pagename, templatename, context, doctree):
    meta = app.env.metadata.get(pagename, {})
    tags = context.get("metatags", "")
    if meta.get("description"):
        desc = meta["description"].replace('"', "&quot;")
        tags = re.sub(r'<meta property="og:description"[^>]*>\n?', "", tags)
        tags += f'\n<meta name="description" content="{desc}" />'
        tags += f'\n<meta property="og:description" content="{desc}" />'
    if google_site_verification:
        tags += f'\n<meta name="google-site-verification" content="{google_site_verification}" />'
    context["metatags"] = tags


def setup(app):
    app.add_role("conf", _conf_role)
    app.connect("source-read", _source_read)
    app.connect("html-page-context", _page_context)

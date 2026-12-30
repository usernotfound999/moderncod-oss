"""Run with python3 tools/check_translations.py. No game or Gradle classpath needed."""

import json
import re
import sys
from pathlib import Path

MAIN = Path(__file__).resolve().parents[1] / "src/main"
ASSETS = MAIN / "resources/assets/moderncod"
TOKEN = re.compile(
    r'//[^\n]*|/\*.*?\*/|""".*?"""|"(?:\\.|[^"\\])*"|'
    r"'(?:\\.|[^'\\])*'|\w+|\S", re.S
)
KEY = re.compile(r"(?:\w+\.moderncod[._].+|key\.categories\.moderncod|moderncod\.configuration\..+)")
HAN = re.compile(r"[\u3400-\u9fff]")
PLACEHOLDER = re.compile(r"%%|%(?:([1-9]\d*)\$)?s")


def load_json(path):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError(f"{path.name}: duplicate key {key}")
            result[key] = value
        return result

    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique)


def arguments(value):
    """Normalize unnumbered %s, allowing translators to reorder numbered arguments."""
    if not isinstance(value, str) or not value.strip():
        raise ValueError("expected a nonempty string")
    if "%" in PLACEHOLDER.sub("", value):
        raise ValueError("use %s, %1$s, … or %%")
    indices = []
    next_index = 1
    for match in PLACEHOLDER.finditer(value):
        if match[0] == "%%":
            continue
        if match[1]:
            indices.append(int(match[1]))
        else:
            indices.append(next_index)
            next_index += 1
    if indices and max(indices) != len(set(indices)):
        raise ValueError("skipped argument index")
    return sorted(indices)


def call_arity(tokens, start):
    # Count top-level commas after the key in a literal Component.translatable call.
    depth = count = 0
    for index in range(start, len(tokens)):
        token = tokens[index][0]
        if token == ")" and depth == 0:
            return count
        if token in ("(", "[", "{"):
            depth += 1
        elif token in (")", "]", "}"):
            depth -= 1
        elif token == "," and depth == 0:
            count += 1
    raise ValueError("unterminated translation call")


def check_java(path, signatures, errors):
    source = path.read_text(encoding="utf-8")
    tokens = [m for m in TOKEN.finditer(source) if not m[0].startswith(("//", "/*"))]
    for i, match in enumerate(tokens):
        if not match[0].startswith('"'):
            continue
        text = re.sub(r"\\u+([0-9a-fA-F]{4})", lambda m: chr(int(m[1], 16)), match[0][1:-1])
        line = source.count("\n", 0, match.start()) + 1
        where = f"{path.name}:{line}"
        before = [t[0] for t in tokens[max(0, i - 4):i]]
        direct_label = before == ["Component", ".", "literal", "("] or re.search(
            r"\b(?:drawString|drawCenteredString)\s*\([^,()]+,\s*$", source[max(0, match.start() - 100):match.start()]
        )
        if HAN.search(text) or (direct_label and re.search("[a-zA-Z]", text)):
            errors.append(f"{where}: hardcoded text {text!r}")
        keys = [text] if KEY.fullmatch(text) else []
        if before[-2:] == ["translation", "("]:
            keys.append(text + ".tooltip")
        if before == ["GameRules", ".", "register", "("]:
            keys.extend(["gamerule." + text, "gamerule." + text + ".description"])
        if before == ["ITEMS", ".", "register", "("]:
            keys.append("item.moderncod." + text)
        for key in keys:
            if key not in signatures:
                errors.append(f"{where}: missing {key}")
        if before == ["Component", ".", "translatable", "("] and text in signatures:
            expected = max(signatures[text], default=0)
            actual = call_arity(tokens, i + 1)
            if expected != actual:
                errors.append(f"{where}: {text} expects {expected} arguments, got {actual}")


def main():
    errors = []
    translations = {}
    for locale in ("en_us", "zh_cn"):
        signatures = translations[locale] = {}
        for key, value in load_json(ASSETS / "lang" / f"{locale}.json").items():
            try:
                signatures[key] = arguments(value)
                if locale == "en_us" and HAN.search(value):
                    errors.append(f"{locale}: untranslated text in {key}")
            except ValueError as exc:
                errors.append(f"{locale}: {key}: {exc}")
    en, zh = translations["en_us"], translations["zh_cn"]
    for key in sorted(en.keys() | zh.keys()):
        if key not in en or key not in zh:
            errors.append(f"{'en_us' if key not in en else 'zh_cn'}: missing {key}")
        elif en[key] != zh[key]:
            errors.append(f"{key}: argument mismatch {en[key]} vs {zh[key]}")
    for sound, definition in load_json(ASSETS / "sounds.json").items():
        if definition.get("subtitle") not in en:
            errors.append(f"sounds.json: missing subtitle for {sound}")
    sources = sorted((MAIN / "java").rglob("*.java"))
    for path in sources:
        check_java(path, en, errors)
    if errors:
        sys.exit("\n".join(errors))
    print(f"OK: {len(en)} keys per locale, {len(sources)} Java files, sound subtitles")


if __name__ == "__main__":
    main()

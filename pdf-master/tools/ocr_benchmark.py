#!/usr/bin/env python3
"""English OCR benchmark behind PDF_ENGINE_EVALUATION.md. Runs on a computer, never in the app.

    python ocr_benchmark.py make DIR FONTS_DIR [RECEIPTS_DIR]
    python ocr_benchmark.py run DIR tesseract TESSDATA_DIR [--flat] [--limit N]
    python ocr_benchmark.py run DIR rapidocr [--limit N]

FONTS_DIR holds .ttf files. RECEIPTS_DIR holds scans NNN.jpg with NNN.csv (x1,y1,..,x4,y4,TEXT), as in the public
ICDAR-2019 SROIE set; the scans are not part of this repository.
Needs: numpy pillow opencv-python-headless, and tesserocr or rapidocr + onnxruntime.
"""
import argparse, collections, glob, io, json, os, random, re, resource, time, unicodedata
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

SENTENCES = """This Agreement is made on 14 March 2026 between Northfield Consulting Ltd. and the Client named below.
The Client shall pay all undisputed invoices within thirty (30) days of receipt by bank transfer.
Either party may terminate this Agreement by giving at least 60 days' written notice to the other party.
Total amount due: $12,847.50 (incl. 8.25% sales tax). Reference no. INV-2026-00417.
Please contact our office at +1 (415) 555-0132 or support@example.com with any questions.
The results in Table 4 show a mean difference of 0.37 mm (95% CI 0.21-0.53; p < 0.001).
Patients were followed up for 24 months; 1,206 of 1,350 participants completed the study.
Shipping address: 221B Baker Street, London NW1 6XE, United Kingdom.
Section 7.3: The Supplier's liability is limited to £500,000 in any contract year.
Our café résumé workshop opens at 9:30 a.m. on Monday, Wednesday and Friday.
Employees must submit Form W-4 and proof of eligibility before their first working day.
Quarterly revenue rose 18% to €3.4 million, while operating costs fell by almost a tenth.
Do not expose the battery to temperatures above 60 °C (140 °F) or dispose of it in fire.
I hereby certify that the information provided above is true and complete to the best of my knowledge.
Students whose applications are received after the deadline will be placed on a waiting list.
The quick brown fox jumps over the lazy dog while 7 wizards box 5 dozen liquor jugs.""".split("\n")


def page(font, pt, dpi, columns):
    """A Letter page with a title and shuffled sentences; returns the picture and its text."""
    k = dpi / 72
    im = Image.new("L", (int(612 * k), int(792 * k)), 252)
    d = ImageDraw.Draw(im)
    f, h = ImageFont.truetype(font, int(pt * k)), ImageFont.truetype(font, int(pt * 1.6 * k))
    title = "Services Agreement" if columns == 1 else "Annual Research Summary"
    d.text((60 * k, 50 * k), title, font=h, fill=15)
    words = title.split()
    width, y, col = (612 - 120 - 24 * (columns - 1)) / columns * k, 90 * k, 0
    order = SENTENCES[:]
    random.shuffle(order)
    for s in order:
        line, lines = "", []
        for w in s.split():
            if d.textlength(line + " " + w, font=f) > width:
                lines.append(line)
                line = w
            else:
                line = (line + " " + w).strip()
        lines.append(line)
        if y + len(lines) * pt * 1.35 * k > 740 * k:
            col, y = col + 1, 90 * k
            if col >= columns:
                break
        for l in lines:
            d.text((60 * k + col * (width + 24 * k), y), l, font=f, fill=20)
            y += pt * 1.35 * k
            words += l.split()
        y += pt * 0.7 * k
    return im, " ".join(words)


def photo(im):
    """Slight tilt, blur, uneven light, sensor noise and JPEG compression."""
    a = im.rotate(random.uniform(-1.5, 1.5), Image.BICUBIC, fillcolor=250).filter(ImageFilter.GaussianBlur(im.width / 1700))
    a = np.asarray(a, dtype=np.float32)
    a = a * np.linspace(0.62, 1.0, a.shape[1])[None, :] * np.linspace(1, 0.8, a.shape[0])[:, None] + np.random.normal(0, 6, a.shape)
    b = io.BytesIO()
    Image.fromarray(np.clip(a, 0, 255).astype("uint8")).save(b, "JPEG", quality=70)
    return Image.open(b).convert("L")


def fax(im):
    a = np.asarray(im.filter(ImageFilter.GaussianBlur(0.6)), dtype=np.float32) + np.random.normal(0, 35, im.size[::-1])
    return Image.fromarray(((a > 150) * 255).astype("uint8"))


def make(out, fonts, receipts):
    os.makedirs(out, exist_ok=True)
    np.random.seed(7)
    files, man = sorted(glob.glob(os.path.join(fonts, "*.ttf"))), []
    for i in range(16):
        for kind, dpi, fx in (("clean300", 300, None), ("clean150", 150, None), ("photo200", 200, photo), ("fax200", 200, fax)):
            random.seed(100 + i)
            im, text = page(files[i % len(files)], [9, 10, 11, 12][i % 4], dpi, 1 + (i % 3 == 2))
            n = f"{kind}_{i:02d}.jpg"
            (fx(im) if fx else im).save(os.path.join(out, n), quality=92)
            man.append(dict(file=n, set=kind, dpi=dpi, text=text))
    for p in sorted(glob.glob(os.path.join(receipts, "*.jpg")))[:60] if receipts else []:
        rows = open(p[:-3] + "csv", encoding="utf8", errors="ignore")
        im = Image.open(p).convert("L")
        im.thumbnail((2600, 2600))
        n = "receipt_" + os.path.basename(p)
        im.save(os.path.join(out, n), quality=92)
        man.append(dict(file=n, set="receipt", dpi=0, text=" ".join(r.split(",", 8)[8].strip() for r in rows if r.count(",") >= 8)))
    json.dump(man, open(os.path.join(out, "manifest.json"), "w"))


def even_out(a):
    """The same correction as ImagePipeline.evenOut in the app."""
    h, w = a.shape
    c = max(8, max(w, h) // 96)
    gh, gw = (h + c - 1) // c, (w + c - 1) // c
    cells = np.pad(a, ((0, gh * c - h), (0, gw * c - w)), "edge").reshape(gh, c, gw, c).transpose(0, 2, 1, 3).reshape(gh, gw, -1)
    g = cv2.dilate(np.percentile(cells, 80, axis=2).astype(np.float32), np.ones((3, 3)))
    g = cv2.resize(cv2.blur(g, (5, 5), borderType=cv2.BORDER_REPLICATE), (gw * c, gh * c), interpolation=cv2.INTER_LINEAR)[:h, :w]
    return np.clip(a * 255.0 / np.maximum(g, 40), 0, 255).astype(np.uint8)


def words(s):
    s = unicodedata.normalize("NFKC", s).lower().replace("\u2019", "'").replace("\u2013", "-")
    return [w for w in (re.sub(r"^[^\w$£€+]+|[^\w%]+$", "", x) for x in s.split()) if w]


def score(text, truth):
    """Precision and recall over words, independent of reading order."""
    a, b = collections.Counter(words(text)), collections.Counter(words(truth))
    k = sum((a & b).values())
    return k / max(1, sum(a.values())), k / max(1, sum(b.values()))


def run(a):
    if a.engine == "tesseract":
        import tesserocr
        api = tesserocr.PyTessBaseAPI(path=a.model, lang="eng", oem=tesserocr.OEM.LSTM_ONLY, psm=3)

        def read(img, dpi):
            api.SetImage(Image.fromarray(img))
            api.SetVariable("user_defined_dpi", str(dpi or 200))
            return api.GetUTF8Text()
    else:
        from rapidocr import RapidOCR
        e = RapidOCR(params={"EngineConfig.onnxruntime.intra_op_num_threads": 1, "EngineConfig.onnxruntime.inter_op_num_threads": 1})
        read = lambda img, dpi: " ".join(e(img).txts or [])
    res, seen = collections.defaultdict(list), collections.Counter()
    for m in json.load(open(os.path.join(a.dir, "manifest.json"))):
        seen[m["set"]] += 1
        if seen[m["set"]] > a.limit:
            continue
        img = cv2.imread(os.path.join(a.dir, m["file"]), cv2.IMREAD_GRAYSCALE)
        t = time.time()
        text = read(even_out(img) if a.flat else img, m["dpi"])
        res[m["set"]].append((*score(text, m["text"]), time.time() - t))
    for s, v in res.items():
        p, r, t = (sum(x[i] for x in v) / len(v) for i in range(3))
        print(f"{s:9s} n={len(v):2d} precision={p:.3f} recall={r:.3f} F1={2 * p * r / max(1e-9, p + r):.3f} {t:.2f} s/page")
    print("peak memory MB", resource.getrusage(resource.RUSAGE_SELF).ru_maxrss // 1024)


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    m = sub.add_parser("make")
    m.add_argument("dir"), m.add_argument("fonts"), m.add_argument("receipts", nargs="?")
    r = sub.add_parser("run")
    r.add_argument("dir"), r.add_argument("engine", choices=["tesseract", "rapidocr"]), r.add_argument("model", nargs="?")
    r.add_argument("--flat", action="store_true"), r.add_argument("--limit", type=int, default=999)
    a = ap.parse_args()
    make(a.dir, a.fonts, a.receipts) if a.cmd == "make" else run(a)

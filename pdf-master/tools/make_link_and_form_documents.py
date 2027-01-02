"""Writes links.pdf, forms.pdf, needap.pdf, hybrid.pdf and xfa.pdf: documents with every kind of link and form field.
Usage: make_link_and_form_documents.py OUTPUT_FOLDER   (needs reportlab and pypdf)"""
import io, os, sys
from reportlab.pdfgen import canvas
from pypdf import PdfReader, PdfWriter
from pypdf.generic import ArrayObject, BooleanObject, DecodedStreamObject, DictionaryObject, FloatObject, NameObject, NullObject, NumberObject, TextStringObject
out = sys.argv[1]
p = lambda n: os.path.join(out, n)
A4 = (595.276, 841.89)
N, T = NameObject, TextStringObject
def D(**k): return DictionaryObject({N("/" + a): b for a, b in k.items()})
def nums(*v): return ArrayObject(FloatObject(x) for x in v)

# ------------------------------------------------------------ links
b = io.BytesIO(); c = canvas.Canvas(b, pagesize=A4, invariant=1)
rows = ["Website", "Email", "Section on page 3", "Named place on page 2", "Script", "Program", "Other file", "Disguised website", "Last page", "Phone", "Send form"]
c.setFont("Helvetica", 14)
for i, t in enumerate(rows): c.drawString(72, 760 - i * 40, t)
c.drawString(72, 300, "See https://plain.example.org/path or write to info@plain.example.org today."); c.showPage()
for i in (2, 3): c.setFont("Helvetica", 30); c.drawString(72, 700, f"PAGE {i}"); c.drawString(72, 300, "Section" if i == 3 else "Place"); c.showPage()
c.setFont("Helvetica", 14); c.drawString(72, 700, "Turned page"); c.showPage(); c.save()
w = PdfWriter(clone_from=PdfReader(b)); pg = [x.indirect_reference for x in w.pages]
def dest(i, *v): return ArrayObject([pg[i], *v])
uri = lambda u: D(S=N("/URI"), URI=T(u))
w._root_object[N("/Names")] = D(Dests=D(Names=ArrayObject([T("place"), dest(1, N("/XYZ"), NullObject(), FloatObject(330), NullObject())])))
acts = [uri("https://example.com/start?a=1"), uri("mailto:someone@example.com?subject=Hello"), D(S=N("/GoTo"), D=dest(2, N("/XYZ"), FloatObject(0), FloatObject(330), NullObject())),
        D(S=N("/GoTo"), D=T("place")), D(S=N("/JavaScript"), JS=T("app.alert('x')")), D(S=N("/Launch"), F=T("calc.exe")), D(S=N("/GoToR"), F=T("other.pdf"), D=ArrayObject([NumberObject(1), N("/Fit")])),
        uri("https://www.bank.com@evil.example/login"), D(S=N("/Named"), N=N("/LastPage")), uri("tel:+1-415-555-0132"), D(S=N("/SubmitForm"), F=T("https://example.com/post"))]
def link(a, *r): return w._add_object(D(Type=N("/Annot"), Subtype=N("/Link"), Rect=nums(*r), Border=nums(0, 0, 0), A=a))
w.pages[0][N("/Annots")] = ArrayObject(link(a, 72, 754 - i * 40, 260, 776 - i * 40) for i, a in enumerate(acts))
w.pages[3][N("/Rotate")] = NumberObject(90)
w.pages[3][N("/Annots")] = ArrayObject([link(uri("https://example.com/turned"), 72, 694, 200, 716)])
w.write(p("links.pdf"))

# ------------------------------------------------------------ forms
def base():
    b = io.BytesIO(); c = canvas.Canvas(b, pagesize=A4, invariant=1); c.setFont("Helvetica", 12)
    for y, t in ((780, "Membership form"), (730, "Name"), (690, "Notes"), (600, "Code"), (560, "Newsletter"), (520, "Payment"), (480, "Country"), (440, "Interests"), (360, "City"), (320, "Member number"), (280, "Signature")): c.drawString(72, y, t)
    c.showPage(); c.setFont("Helvetica", 12); c.drawString(72, 780, "Second page"); c.drawString(72, 730, "Name again"); c.showPage(); c.save()
    return PdfWriter(clone_from=PdfReader(b))
def stream(w, data, *bbox):
    s = DecodedStreamObject(); s.set_data(data.encode()); s.update(D(Type=N("/XObject"), Subtype=N("/Form"), BBox=nums(*bbox), Resources=DictionaryObject())); return w._add_object(s)
def form(name, need=False, xfa=None, fields=True, states=True):
    w = base(); pages = [x for x in w.pages]; kids = ArrayObject()
    font = w._add_object(D(Type=N("/Font"), Subtype=N("/Type1"), BaseFont=N("/Helvetica"), Encoding=N("/WinAnsiEncoding")))
    DA = T("/Helv 12 Tf 0 0 0.6 rg")
    def widget(page, r, **k):
        x = D(Type=N("/Annot"), Subtype=N("/Widget"), Rect=nums(*r), P=pages[page].indirect_reference, F=NumberObject(4), MK=D(BC=nums(.4, .4, .4), BG=nums(.95, .97, 1)), **k)
        ref = w._add_object(x); pages[page].setdefault(N("/Annots"), ArrayObject()).append(ref); return ref
    def text(n, page, r, v="", ff=0, **k): kids.append(widget(page, r, FT=N("/Tx"), T=T(n), V=T(v), Ff=NumberObject(ff), DA=DA, **k))
    def box(r):
        wd, ht = r[2] - r[0], r[3] - r[1]
        return {"on": stream(w, f"q 0 0 {wd} {ht} re S 2 w 3 3 m {wd-3} {ht-3} l S 3 {ht-3} m {wd-3} 3 l S Q", 0, 0, wd, ht), "off": stream(w, f"q 0 0 {wd} {ht} re S Q", 0, 0, wd, ht)}
    if fields:
        text("person.name", 0, (200, 722, 450, 742), "Old Name", TU=T("Full name"))
        kids[-1].get_object()[N("/T")] = T("name"); child = kids.pop()
        twin = widget(1, (200, 722, 450, 742))
        # One field with two places, below a parent without a type of its own.
        f = child.get_object(); own = widget(0, (200, 722, 450, 742)); pages[0]["/Annots"].remove(child)
        for k in ("/Rect", "/P", "/Subtype", "/Type", "/F", "/MK"): del f[k]
        f[N("/Kids")] = ArrayObject([own, twin]); own.get_object()[N("/Parent")] = child; twin.get_object()[N("/Parent")] = child
        par = w._add_object(D(T=T("person"), Kids=ArrayObject([child]))); f[N("/Parent")] = par; kids.append(par)
        text("notes", 0, (200, 630, 450, 705), "", 1 << 12)
        text("code", 0, (200, 592, 350, 612), "", 1 << 24, MaxLen=NumberObject(6))
        text("number", 0, (200, 312, 450, 332), "M-1001", 1)
        r = (200, 554, 216, 570); s = box(r)
        kids.append(widget(0, r, FT=N("/Btn"), T=T("news"), V=N("/Off"), AS=N("/Off"), Ff=NumberObject(0), **({"AP": D(N=D(Yes=s["on"], Off=s["off"]))} if states else {})))
        radio = w._add_object(D(FT=N("/Btn"), T=T("pay"), Ff=NumberObject(1 << 15 | 1 << 14), V=N("/Off"), TU=T("Payment"))); rk = ArrayObject()
        for i, n in enumerate(("Card", "Cash", "Bank")):
            r = (200 + i * 60, 514, 216 + i * 60, 530); s = box(r)
            rk.append(widget(0, r, AS=N("/Off"), Parent=radio, AP=D(N=DictionaryObject({N("/" + n): s["on"], N("/Off"): s["off"]}))))
        radio.get_object()[N("/Kids")] = rk; kids.append(radio)
        pair = lambda a, b: ArrayObject([T(a), T(b)])
        kids.append(widget(0, (200, 472, 350, 492), FT=N("/Ch"), T=T("country"), Ff=NumberObject(1 << 17), V=T("de"), Opt=ArrayObject([pair("de", "Germany"), pair("fr", "France"), pair("in", "India")]), DA=DA))
        kids.append(widget(0, (200, 390, 350, 455), FT=N("/Ch"), T=T("interests"), Ff=NumberObject(1 << 21), Opt=ArrayObject(T(x) for x in ("Music", "Sport", "Travel", "Books")), DA=DA))
        kids.append(widget(0, (200, 352, 350, 372), FT=N("/Ch"), T=T("city"), Ff=NumberObject(1 << 17 | 1 << 18), Opt=ArrayObject(T(x) for x in ("Paris", "London")), DA=DA))
        kids.append(widget(0, (200, 262, 450, 296), FT=N("/Sig"), T=T("sig")))
        kids.append(widget(0, (400, 262, 450, 280), FT=N("/Btn"), T=T("send"), Ff=NumberObject(1 << 16), A=D(S=N("/JavaScript"), JS=T("app.alert('never')"))))
    af = D(Fields=kids, DR=D(Font=D(Helv=font)), DA=DA)
    if need: af[N("/NeedAppearances")] = BooleanObject(True)
    if xfa: af[N("/XFA")] = stream(w, xfa, 0, 0, 1, 1)
    w._root_object[N("/AcroForm")] = w._add_object(af); w.write(p(name))
form("forms.pdf")
form("needap.pdf", need=True, states=False)
XFA = '<xdp:xdp xmlns:xdp="http://ns.adobe.com/xdp/"><template/></xdp:xdp>'
form("hybrid.pdf", xfa=XFA)
form("xfa.pdf", xfa=XFA, fields=False)

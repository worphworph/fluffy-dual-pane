"""Fetch only the public official manual, verifying exact user-visible edition."""
from pathlib import Path
from urllib.request import Request,urlopen
import hashlib
p=Path(__file__).parent/"src/main/assets"/"Philips-OLED754-Instrukcja-PL.pdf"
try:
    with urlopen(Request("https://www.documents.philips.com/assets/20230222/5b8f951129ee47dfad81afb100f5b246.pdf",headers={"User-Agent":"Fluffy-Document-Compatibility-Test/1"}),timeout=30) as response:
        data=response.read(10*1024*1024+1)
    expected="ba3179847dec8cdccce20926256e9c89518e6ea47e504617984ce3ce26f35b02"
    if len(data)!=1559358 or hashlib.sha256(data).hexdigest()!=expected or not data.startswith(b"%PDF"):
        raise ValueError("Official edition changed")
    p.write_bytes(data)
    print("PHILIPS_OFFICIAL_EXACT_SHA_OK",len(data),expected)
except Exception as e:
    print("PHILIPS_OFFICIAL_FETCH_UNAVAILABLE",type(e).__name__)

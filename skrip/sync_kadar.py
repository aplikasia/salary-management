"""Salin kadar.json ke dalam index.html (nilai asas bila tiada internet). Jalankan setiap kali kadar.json berubah."""
import json,re,pathlib
r=pathlib.Path(__file__).resolve().parent.parent
j=json.dumps(json.loads((r/'kadar.json').read_text('utf8')),ensure_ascii=False,separators=(',',':'))
p=r/'index.html';s=p.read_text('utf8')
s,n=re.subn(r'/\*KADAR\*/.*?/\*KADAR\*/',lambda m:'/*KADAR*/'+j+'/*KADAR*/',s,flags=re.S)
assert n==1;p.write_text(s,'utf8')

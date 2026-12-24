"""Daftar huruf model pembaca + penyesuaiannya ke huruf Jepang. Pakai: huruf.py <inference.yml> <hurufjp.json> <hasil huruf.txt>
Tiap baris: huruf, tab, lalu kosong (dipakai apa adanya), nomor huruf penggantinya, atau x (huruf asing yang dibuang)."""
import json,re,sys
t=open(sys.argv[1],encoding='utf8').read(); L=[]
for x in re.findall(r"^  - ?(.*)$",t[t.index('character_dict'):],re.M):
    if len(x)>1 and x[0]==x[-1]=="'": x=x[1:-1].replace("''","'")
    elif len(x)>1 and x[0]==x[-1]=='"': x=x[1:-1].encode().decode('unicode_escape')
    L.append(x)
K=['']+L+[' ']; J=json.load(open(sys.argv[2])); P={int(a):b for a,b in J['peta'].items()}; P[K.index('壳')]=K.index('売'); M=set(J['mati'])
assert not any('\t' in c or '\n' in c for c in K)
open(sys.argv[3],'w',encoding='utf8',newline='\n').write('\n'.join(c+'\t'+(str(P[i]) if i in P else 'x' if i in M else '') for i,c in enumerate(K)))
print(len(K),'huruf')

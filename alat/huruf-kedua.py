"""Daftar huruf pembaca kedua, dicocokkan ke daftar huruf.txt. Pakai: huruf-kedua.py <dict.txt> <huruf.txt> <hasil huruf-kedua.txt>
Tiap baris satu kelas keluaran model: nomor huruf di huruf.txt, x (dibuang), atau + diikuti huruf yang belum ada di huruf.txt."""
import sys
L=[l.split('\t') for l in open(sys.argv[2],encoding='utf8').read().split('\n')]; ID={}
for i,l in enumerate(L): ID.setdefault(l[0],i)
P=lambda i:'x' if L[i][1]=='x' else L[i][1] or str(i)
V=['']+[l.strip('\r\n') for l in open(sys.argv[1],encoding='utf8')]+[' ']; assert all(len(v)<2 for v in V)
open(sys.argv[3],'w',encoding='utf8',newline='\n').write('\n'.join(P(ID[v]) if v in ID else '+'+v for v in V)); print(len(V),'huruf,',sum(v not in ID for v in V),'baru')

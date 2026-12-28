"""Independent round trip: OPSIN reads each name, RDKit compares the structure."""
import json,sys,collections
from rdkit import Chem,RDLogger
from py2opsin import py2opsin
RDLogger.DisableLog('rdApp.*')
data=json.load(open(sys.argv[1]));T={1:Chem.BondType.SINGLE,2:Chem.BondType.DOUBLE,3:Chem.BondType.TRIPLE,1.5:Chem.BondType.AROMATIC}
rows=[]
for d in data:
    m=Chem.RWMol()
    for a in d['atoms']:
        x=Chem.Atom(a['element']);x.SetFormalCharge(a.get('charge') or 0);m.AddAtom(x)
    for b in d['bonds']:
        m.AddBond(b['a'],b['b'],T[b['order']])
        if b['order']==1.5:
            for i in(b['a'],b['b']):m.GetAtomWithIdx(i).SetIsAromatic(True)
            m.GetBondBetweenAtoms(b['a'],b['b']).SetIsAromatic(True)
    Chem.SanitizeMol(m);s=Chem.MolToSmiles(m)
    for main,tr,en in d['names']:rows.append((d['topic'],main,tr,en,s))
res=[]
for i in range(0,len(rows),4000):res+=py2opsin([r[3] for r in rows[i:i+4000]])
c=collections.Counter();bad=[];un=[]
for r,o in zip(rows,res):
    k='main' if r[1] else 'alias'
    if not o:c[k+'_unparsed']+=1;un.append(r);continue
    q=Chem.MolFromSmiles(o);
    if q and Chem.MolToSmiles(q,isomericSmiles=False)==r[4]:c[k+'_ok']+=1
    else:c[k+'_MISMATCH']+=1;bad.append((*r,o))
print(dict(c));print('MISMATCH');[print(b) for b in bad[:60]];print('UNPARSED');[print(b) for b in un[:60]]
sys.exit(bool(bad))

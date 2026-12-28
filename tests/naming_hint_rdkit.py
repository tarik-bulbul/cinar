"""Independent SMARTS checks for naming-game group labels and occurrence counts."""
import json,os
from pathlib import Path
from rdkit import Chem,RDLogger
RDLogger.DisableLog('rdApp.*')
base=Path(os.environ.get('ORGANIK_QA_DIR',str(Path(__file__).resolve().parent/'results')))
patterns={
 'alkene':'[C]=[C]','alkyne':'[C]#[C]','aromatic':'c1ccccc1',
 'alcohol':'[OX2H1][CX4]','phenol':'[OX2H1][c]',
 'enol':'[OX2H1][CX3;!$(C=O)]','ynol':'[OX2H1][CX2]',
 'ether':'[OD2]([#6;!$(C=O)])[#6;!$(C=O)]',
 'aldehyde':'[CX3H1,H2;!$(C(=O)[O,N,F,Cl,Br,I])]=[OX1]',
 'ketone':'[#6][CX3](=[OX1])[#6]','acid':'[CX3](=[OX1])[OX2H1]',
 'ester':'[CX3](=[OX1])[OX2][#6]',
 'amine':'[NX3H2][#6;!$(C=O)]','nitro':'[N+](=[O])[O-]',
 'amide':'[CX3](=[OX1])[NX3H2]','acyl':'[CX3](=[OX1])[F,Cl,Br,I]',
 'hydrazine':'[#6][NX3H1][NX3H2]'
}
# Halo classification intentionally covers alkyl, aryl and vinyl carbon bonds.
for symbol in ['F','Cl','Br','I']:patterns['halo-'+symbol]=f'[#6;!$(C=O)][{symbol}]'
queries={k:Chem.MolFromSmarts(v) for k,v in patterns.items()};assert all(queries.values())
checked=0;errors=[]
for line in (base/'hint-samples.jsonl').read_text().splitlines():
 q=json.loads(line);m=q['molecule'];rw=Chem.RWMol()
 try:
  for a in m['atoms']:
   atom=Chem.Atom(a['element']);atom.SetFormalCharge(a.get('charge',0));rw.AddAtom(atom)
  for b in m['bonds']:
   rw.AddBond(b['a'],b['b'],{1:Chem.BondType.SINGLE,1.5:Chem.BondType.AROMATIC,2:Chem.BondType.DOUBLE,3:Chem.BondType.TRIPLE}[b['order']])
   if b['order']==1.5:
    rw.GetAtomWithIdx(b['a']).SetIsAromatic(True);rw.GetAtomWithIdx(b['b']).SetIsAromatic(True)
  mol=rw.GetMol();Chem.SanitizeMol(mol)
  expected={k:len(mol.GetSubstructMatches(p)) for k,p in queries.items()};expected={k:n for k,n in expected.items() if n}
  actual={r['kind']:r['count'] for r in q['rows']};assert expected==actual,f'{expected} != {actual}'
  checked+=1
 except Exception as e:errors.append({'name':q['name'],'error':str(e)})
report={'checked':checked,'independentSMARTS':True,'allLabelsAndCountsCorrect':not errors,'errors':errors}
(base/'naming-hint-rdkit-result.json').write_text(json.dumps(report,ensure_ascii=False,indent=2));print(json.dumps({**report,'errors':errors[:12]},ensure_ascii=False,indent=2));assert not errors

"""Independent formula, valence, identity and exact motif checks for examples."""
import json,os,re
from pathlib import Path
from rdkit import Chem,RDLogger
from rdkit.Chem import rdMolDescriptors
RDLogger.DisableLog('rdApp.*')
base=Path(os.environ.get('ORGANIK_QA_DIR',str(Path(__file__).resolve().parent/'results')))
patterns={
 'alkene':'[C]=[C]','alkyne':'[C]#[C]','aromatic':'c1ccccc1',
 'alcohol':'[OX2H1][CX4]','phenol':'[OX2H1][c]',
 'enol':'[OX2H1][CX3;!$(C=O)]','ynol':'[OX2H1][CX2]',
 'ether':'[OD2]([#6;!$(C=O)])[#6;!$(C=O)]',
 'aldehyde':'[CX3H1,H2;!$(C(=O)[O,N,F,Cl,Br,I])]=[OX1]',
 'ketone':'[#6][CX3](=[OX1])[#6]','acid':'[CX3](=[OX1])[OX2H1]',
 'ester':'[CX3](=[OX1])[OX2][#6]','amine':'[NX3H2][#6;!$(C=O)]',
 'nitro':'[N+](=[O])[O-]','amide':'[CX3](=[OX1])[NX3H2]',
 'acyl':'[CX3](=[OX1])[F,Cl,Br,I]','hydrazine':'[#6][NX3H1][NX3H2]'
}
for symbol in ['F','Cl','Br','I']:patterns['halo-'+symbol]=f'[#6;!$(C=O)][{symbol}]'
queries={k:Chem.MolFromSmarts(v) for k,v in patterns.items()};assert all(queries.values())
errors=[];checked=0;selected=0;seen={};identities={}
def counts(s):return {a:int(b or 1) for a,b in re.findall(r'([A-Z][a-z]?)(\d*)',s)}
for line in (base/'example-samples.jsonl').read_text().splitlines():
 q=json.loads(line);m=q['molecule'];rw=Chem.RWMol()
 try:
  for a in m['atoms']:
   atom=Chem.Atom(a['element']);atom.SetFormalCharge(a.get('charge',0));rw.AddAtom(atom)
  for b in m['bonds']:
   rw.AddBond(b['a'],b['b'],{1:Chem.BondType.SINGLE,1.5:Chem.BondType.AROMATIC,2:Chem.BondType.DOUBLE,3:Chem.BondType.TRIPLE}[b['order']])
   if b['order']==1.5:
    rw.GetAtomWithIdx(b['a']).SetIsAromatic(True);rw.GetAtomWithIdx(b['b']).SetIsAromatic(True)
  mol=rw.GetMol();Chem.SanitizeMol(mol)
  motifs={k:len(mol.GetSubstructMatches(p)) for k,p in queries.items()};motifs={k:n for k,n in motifs.items() if n}
  actual={r['kind']:r['count'] for r in q['rows']};assert actual==motifs,(actual,motifs)
  if q['kind']=='selected':
   selection=q['selection'];wanted={k:1 for k in ['halo','alkene','alkyne'] if selection[k]}
   if selection['group']:wanted[selection['group']]=1
   found={k:n for k,n in motifs.items() if not k.startswith('halo-')}
   halos=sum(n for k,n in motifs.items() if k.startswith('halo-'))
   if halos:found['halo']=halos
   assert found==wanted,(found,wanted);selected+=1
  assert counts(rdMolDescriptors.CalcMolFormula(mol))==counts(q['formula'])
  smiles=Chem.MolToSmiles(mol)+'|'+m.get('stereo',{}).get('type','unspecified')
  if q['key'] in seen:assert seen[q['key']]==smiles
  if smiles in identities:assert identities[smiles]==q['key']
  seen[q['key']]=smiles;identities[smiles]=q['key'];checked+=1
 except Exception as e:errors.append({'name':q['name'],'selection':q['selection'],'error':str(e)})
report={'checked':checked,'selectedChecked':selected,'distinctStructures':len(identities),'independentSMARTS':True,'exactSelectedFeatures':not errors,'formulaAndValence':not errors,'allDisplayedLabelsCorrect':not errors,'errors':errors}
(base/'examples-rdkit-result.json').write_text(json.dumps(report,ensure_ascii=False,indent=2));print(json.dumps({**report,'errors':errors[:12]},ensure_ascii=False,indent=2));assert not errors

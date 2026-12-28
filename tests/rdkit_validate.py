"""Validate generated graph formulas, valence, and exact identity with RDKit."""
import json,re,os
from pathlib import Path
from rdkit import Chem
from rdkit.Chem import rdMolDescriptors
from rdkit import RDLogger
RDLogger.DisableLog('rdApp.*')
base=Path(os.environ.get('ORGANIK_QA_DIR',str(Path(__file__).resolve().parent/'results')))
keys={};smiles_keys={};count=0;errors=[]
def formula_counts(s):return {a:int(b or 1) for a,b in re.findall(r'([A-Z][a-z]?)(\d*)',s)}
for line in (base/'generated-samples.jsonl').read_text().splitlines():
 q=json.loads(line);m=q['molecule'];rw=Chem.RWMol()
 try:
  for a in m['atoms']:
   atom=Chem.Atom(a['element']);atom.SetFormalCharge(a.get('charge',0));rw.AddAtom(atom)
  for b in m['bonds']:
   rw.AddBond(b['a'],b['b'],{1:Chem.BondType.SINGLE,1.5:Chem.BondType.AROMATIC,2:Chem.BondType.DOUBLE,3:Chem.BondType.TRIPLE}[b['order']])
   if b['order']==1.5:
    rw.GetAtomWithIdx(b['a']).SetIsAromatic(True);rw.GetAtomWithIdx(b['b']).SetIsAromatic(True)
  mol=rw.GetMol();Chem.SanitizeMol(mol)
  expected=rdMolDescriptors.CalcMolFormula(mol)
  assert formula_counts(expected)==formula_counts(q['formula']),f"Formula: {expected} / {q['formula']}"
  smiles=Chem.MolToSmiles(mol,canonical=True)+'|'+m.get('stereo',{}).get('type','unspecified')
  if q['key'] in keys:assert keys[q['key']]==smiles,'Different structures share an identity'
  if smiles in smiles_keys:assert smiles_keys[smiles]==q['key'],'Same structure has two identities'
  keys[q['key']]=smiles;smiles_keys[smiles]=q['key'];count+=1
 except Exception as e:errors.append({'name':q['name'],'error':str(e)})
result={'checked':count,'distinctStructures':len(smiles_keys),'errors':errors}
(base/'rdkit-result.json').write_text(json.dumps(result,ensure_ascii=False,indent=2))
print(json.dumps({**result,'errors':errors[:20]},ensure_ascii=False,indent=2))
assert not errors

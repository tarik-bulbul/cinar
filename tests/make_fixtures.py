"""Independent SMILES fixtures, for nomenclature and structural validation.
RDKit builds these graphs; the app must independently name them correctly.
Run in this folder using Python with rdkit installed.
"""
import json
from pathlib import Path
from rdkit import Chem

references=[
 ('CC(C)C','alkane','2-metilpropan',['izobütan'],'44'),
 ('CC(C)(C)C','alkane','2,2-dimetilpropan',['neopentan'],'44'),
 ('CC(C)(C)CC(C)C','alkane','2,2,4-trimetilpentan',[],'44'),
 ('CCC(Br)C(Br)CCC','halo','3,4-dibromoheptan',[],'40'),
 ('CCC(CC)C','alkane','3-metilpentan',[],'41'),
 ('CC(=C(C)C)C','alkene','2,3-dimetilbüt-2-en',['2,3-dimetil-2-büten'],'66–67'),
 ('C=CC=C','alkene','büta-1,3-dien',['1,3-bütadien'],'66'),
 ('C=CC#C','alkyne','büt-1-en-3-in',['1-büten-3-in'],'95'),
 ('CC#CCC','alkyne','pent-2-in',['2-pentin','etil metil asetilen'],'94'),
 ('CC#CC(Cl)=C(Cl)CC','alkyne','4,5-diklorohept-4-en-2-in',['4,5-dikloro-4-hepten-2-in'],'95'),
 ('C1CCC1','cyclic','siklobütan',[],'48'),
 ('OC1CCCC1','cyclic','siklopentan-1-ol',['siklopentanol'],'131'),
 ('OC1CC(O)C1','cyclic','siklobütan-1,3-diol',['1,3-siklobütandiol'],'131'),
 ('c1ccccc1','aromatic','benzen',[],'113'),
 ('Cc1ccccc1','aromatic','metilbenzen',['toluen'],'114'),
 ('Cc1ccccc1C','aromatic','1,2-dimetilbenzen',['o-ksilen'],'115'),
 ('Cc1cc(C)ccc1','aromatic','1,3-dimetilbenzen',['m-ksilen'],'115'),
 ('Cc1ccc(C)cc1','aromatic','1,4-dimetilbenzen',['p-ksilen'],'115'),
 ('Oc1ccccc1','aromatic','fenol',['hidroksibenzen'],'114'),
 ('Nc1ccccc1','aromatic','anilin',['aminobenzen'],'114'),
 ('O=Cc1ccccc1','aromatic','benzaldehit',[],'114'),
 ('O=C(O)c1ccccc1','aromatic','benzoik asit',[],'114'),
 ('O=C(O)c1ccccc1O','aromatic','2-hidroksibenzoik asit',['salisilik asit','o-hidroksibenzoik asit'],'196'),
 ('Brc1ccc(Cl)cc1','aromatic','1-bromo-4-klorobenzen',[],'IUPAC brief guide §7'),
 ('CCO','alcohol','etanol',['etil alkol'],'130'),
 ('CC(O)C','alcohol','propan-2-ol',['2-propanol','izopropil alkol'],'130'),
 ('CC(O)C(Br)(C)C','alcohol','3-bromo-3-metilbütan-2-ol',['3-bromo-3-metil-2-bütanol'],'130'),
 ('C=CCCO','alcohol','büt-3-en-1-ol',['3-büten-1-ol'],'131'),
 ('OCCO','alcohol','etan-1,2-diol',['etandiol','glikol'],'129–130'),
 ('OCC(O)CO','alcohol','propan-1,2,3-triol',['gliserin'],'129'),
 ('COC','ether','metoksimetan',['dimetil eter'],'146'),
 ('COCC','ether','metoksietan',['etil metil eter'],'146'),
 ('CCOC(C)CC','ether','2-etoksibütan',[],'146'),
 ('COc1ccccc1','ether','metoksibenzen',['metil fenil eter'],'146'),
 ('C=O','aldehyde','metanal',['formaldehit'],'158'),
 ('CC=O','aldehyde','etanal',['asetaldehit'],'158'),
 ('CC(C)CC(C)C=O','aldehyde','2,4-dimetilpentanal',[],'158'),
 ('OCCC=O','aldehyde','3-hidroksipropanal',[],'158'),
 ('CC(C)(C)C(O)C=O','aldehyde','2-hidroksi-3,3-dimetilbütanal',[],'159'),
 ('O=CCCC=O','aldehyde','bütandial',['1,4-bütandial'],'159'),
 ('CC(=O)C','ketone','propan-2-on',['aseton','dimetil keton','propanon'],'171'),
 ('CC(=O)CC','ketone','bütan-2-on',['etil metil keton','2-bütanon'],'171'),
 ('CC(=O)CC(=O)C','ketone','pentan-2,4-dion',['2,4-pentandion'],'171'),
 ('O=C1CCCC1','ketone','siklopentan-1-on',['siklopentanon'],'172–174',{'mainCyclic':True}),
 ('O=C1CCCCC1','ketone','siklohekzan-1-on',['siklohekzanon'],'172–174',{'mainCyclic':True}),
 ('CC(=O)c1ccccc1','ketone','1-feniletan-1-on',['asetofenon','metil fenil keton'],'172–174'),
 ('CCC(=O)c1ccccc1','ketone','1-fenilpropan-1-on',['etil fenil keton'],'172–174'),
 ('O=C(c1ccccc1)c1ccccc1','ketone','difenilmetanon',['benzofenon','difenil keton'],'172–174',{'special':'benzophenone'}),
 ('COC1CC1','ether','metoksisiklopropan',['siklopropil metil eter'],'146'),
 ('C1CCC(OC2CC2)CC1','ether','siklopropoksisiklohekzan',['siklohekzil siklopropil eter'],'146 / halka eter kuralı'),
 ('CCCC(C(C)C)CCC','alkane','4-(propan-2-il)heptan',['4-izopropilheptan'],'44–49 / dallanmış alkil kuralı'),
 ('CCCC(C(C)(C)C)CCC','alkane','4-(1,1-dimetiletil)heptan',['4-tersiyer bütilheptan','4-ter-bütilheptan'],'44–49 / dallanmış alkil kuralı'),
 ('O=C(O)CC(O)(C(=O)O)CC(=O)O','acid','2-hidroksipropan-1,2,3-trikarboksilik asit',['sitrik asit'],'186–187',{'polyacid':True}),
 ('O=CO','acid','metanoik asit',['formik asit'],'186'),
 ('CC(=O)O','acid','etanoik asit',['asetik asit'],'186'),
 ('CC(Cl)C(Cl)C(=O)O','acid','2,3-diklorobütanoik asit',[],'186'),
 ('O=C(O)C(=O)O','acid','etandioik asit',['oksalik asit'],'187'),
 ('O=C(O)CC(=O)O','acid','propandioik asit',['malonik asit'],'187'),
 ('CC(O)C(=O)O','acid','2-hidroksipropanoik asit',['laktik asit'],'186'),
 ('NCC(=O)O','acid','2-aminoetanoik asit',['glisin'],'186'),
 ('CC(N)C(=O)O','acid','2-aminopropanoik asit',['alanin'],'186'),
 ('COC(=O)C','ester','metil etanoat',['metil asetat','asetik asit metil esteri'],'198'),
 ('CCOC=O','ester','etil metanoat',['etil formiyat','formik asit etil esteri'],'198'),
 ('COC(=O)CC','ester','metil propanoat',['metil propiyonat'],'198'),
 ('CC(=O)Oc1ccccc1','ester','fenil etanoat',['fenil asetat'],'198'),
 ('COC(=O)c1ccccc1','ester','metil benzoat',['benzoik asit metil esteri'],'199'),
 ('CC[N+](=O)[O-]','nitrogen','nitroetan',[],'128'),
 ('CN','nitrogen','metanamin',['metan-1-amin','metilamin'],'128'),
 ('CC(N)C','nitrogen','propan-2-amin',['izopropilamin'],'128 / IUPAC'),
]
references += [
 ('CC(Cl)CC(F)C','halo','2-kloro-4-floropentan',[],'IUPAC P-14.5 / P-14.4'),
 ('CCC(CC)C(Cl)CCC','halo','4-kloro-3-etilheptan',[],'IUPAC P-14.5'),
 ('CCc1ccc(Cl)cc1','aromatic','1-kloro-4-etilbenzen',[],'IUPAC P-14.5 / P-14.4'),
 ('COc1ccc(Cl)cc1','ether','1-kloro-4-metoksibenzen',[],'IUPAC P-63.2.3'),
 ('CC1CCC=C1','cyclic','3-metilsiklopent-1-en',[],'IUPAC P-14.3 / P-31'),
 ('CC1=CCCC1','cyclic','1-metilsiklopent-1-en',[],'IUPAC P-14.3 / P-31'),
 ('O=C(O)CC(CC)C(Cl)CC','acid','4-kloro-3-etilhekzanoik asit',[],'IUPAC P-14.5'),
 ('C=C','alkene','eten',['etilen'],'66'),
 ('CC=C','alkene','propen',['propilen'],'66'),
 ('C#C','alkyne','etin',['asetilen'],'94'),
 ('Oc1ccccc1C','aromatic','2-metilfenol',['o-krezol'],'IUPAC P-63.1'),
 ('CCN','nitrogen','etanamin',['etan-1-amin','etilamin'],'IUPAC P-62'),
]
rows=[]
for smiles,topic,expected,aliases,page,*extra in references:
 m=Chem.MolFromSmiles(smiles)
 assert m,smiles
 atoms=[{'element':a.GetSymbol(),'charge':a.GetFormalCharge()} for a in m.GetAtoms()]
 bonds=[{'a':b.GetBeginAtomIdx(),'b':b.GetEndAtomIdx(),'order':b.GetBondTypeAsDouble()} for b in m.GetBonds()]
 rings=[{'ids':list(r),'aromatic':all(m.GetAtomWithIdx(i).GetIsAromatic() for i in r)} for r in Chem.GetSymmSSSR(m)]
 rows.append({'molecule':{'atoms':atoms,'bonds':bonds,'rings':rings,'topic':topic,**(extra[0] if extra else {})},'expected':expected,'aliases':aliases,'smiles':smiles,'page':page})
Path(__file__).with_name('fixtures.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2))
print(len(rows),'independent reference fixtures')

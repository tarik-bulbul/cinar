// Regression structure reconstructed from the reported drawing. Test-only;
// the application continues to generate its questions from molecular graphs.
module.exports = function makeReportedStructure(C) {
  const m = C.graph(),
    r = C.ring(m, 6);
  m.topic = 'cyclic';
  C.addOH(m, r[0]);
  C.attach(m, r[1], 'F');
  C.attach(m, r[1], 'C');
  C.attach(m, r[3], 'Cl');
  const side = C.attach(m, r[4], 'C');
  C.attach(m, side, 'C');
  C.attach(m, side, 'C');
  return m;
};

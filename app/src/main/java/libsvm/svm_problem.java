package libsvm;
public class svm_problem implements java.io.Serializable
{
	public int l;
	public double[] y;
	public svm_node[][] x;
	/** Cinar: optional per-example weight of C (C_SVC only), null = all 1. */
	public double[] W;
}

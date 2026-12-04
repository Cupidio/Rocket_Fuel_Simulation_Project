public class MotorGeometry {

    private final double caseRadius; // [m]
    private final double coreRadius; // [m]
    private final double segmentLen; // [m]
    private final double segmentSeparation; // [m]
    private final double headSeparation; // [m]
    private final double aftSeparation; // [m]
    private final int    numSegments;

    public MotorGeometry(double caseRadius, double coreRadius, double segmentLen, double segmentSeparation,
                         double headSeparation, double aftSeparation, int numSegments) {
        this.caseRadius        = InputCheck.requirePositive("Case radius", caseRadius);
        this.coreRadius        = InputCheck.requirePositive("Core radius", coreRadius);
        this.segmentLen        = InputCheck.requirePositive("Segment length", segmentLen);
        this.segmentSeparation = InputCheck.requirePositive("Segment separation", segmentSeparation);
        this.headSeparation    = InputCheck.requirePositive("Head separation", headSeparation);
        this.aftSeparation     = InputCheck.requirePositive("Aft separation", aftSeparation);
        this.numSegments       = InputCheck.requirePositive("Number of segments", numSegments);

        if (coreRadius >= caseRadius) {
            throw new IllegalArgumentException("Core radius must be smaller than case radius");
        }
    }

    public double getCaseRadius()        { return caseRadius; }
    public double getCoreRadius()        { return coreRadius; }
    public double getSegmentLen()        { return segmentLen; }
    public double getSegmentSeparation() { return segmentSeparation; }
    public double getHeadSeparation()    { return headSeparation; }
    public double getAftSeparation()     { return aftSeparation; }
    public int    getNumSegments()       { return numSegments; }
}

package com.pilot.sim.dto.response;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class FlightEpochResponse {
    private Long id;
    private Long flightId;
    private Float crew;
    private Float seat;
    private Float scenario;
    private Integer epochIndex;
    private Float eventLabel;
    private Float stressProbability;
    private Float loadProbability;
    private Float beatsPerMin;
    private Float hrVar;
    private Float headHeadingAvg;
    private Float headHeadingStd;
    private Float pupilDAvg;
    private Float pupilDStd;
    private Float gazeVariance;
    private Float gazeVelAvg;
    private Float gazeVelStd;
    private Float taskLoadIndexSpec;
    private Float engagementIndexSpec;
    private Float hrHrvRatio;
    private Float taskLoadSq;
    private Float beatsPerMinAnchoredZ;
    private Float hrVarAnchoredZ;
    private Float gazeVarianceAnchoredZ;
    private Float gazeVelAvgAnchoredZ;
    private Float pupilDAvgAnchoredZ;
    private Float taskLoadIndexSpecAnchoredZ;
    private Float engagementIndexSpecAnchoredZ;
    private Float hrHrvRatioAnchoredZ;
    private Float taskLoadSqAnchoredZ;
    private Float beatsPerMinAnchoredLag1Z;
    private Float beatsPerMinAnchoredLag2Z;
    private Float beatsPerMinAnchoredGradZ;
    private Float hrVarAnchoredLag1Z;
    private Float hrVarAnchoredLag2Z;
    private Float hrVarAnchoredGradZ;
    private Float gazeVarianceAnchoredLag1Z;
    private Float gazeVarianceAnchoredLag2Z;
    private Float gazeVarianceAnchoredGradZ;
    private Float gazeVelAvgAnchoredLag1Z;
    private Float gazeVelAvgAnchoredLag2Z;
    private Float gazeVelAvgAnchoredGradZ;
    private Float pupilDAvgAnchoredLag1Z;
    private Float pupilDAvgAnchoredLag2Z;
    private Float pupilDAvgAnchoredGradZ;
    private Float taskLoadIndexSpecAnchoredLag1Z;
    private Float taskLoadIndexSpecAnchoredLag2Z;
    private Float taskLoadIndexSpecAnchoredGradZ;
    private Float engagementIndexSpecAnchoredLag1Z;
    private Float engagementIndexSpecAnchoredLag2Z;
    private Float engagementIndexSpecAnchoredGradZ;
    private Float hrHrvRatioAnchoredLag1Z;
    private Float hrHrvRatioAnchoredLag2Z;
    private Float hrHrvRatioAnchoredGradZ;
    private Float taskLoadSqAnchoredLag1Z;
    private Float taskLoadSqAnchoredLag2Z;
    private Float taskLoadSqAnchoredGradZ;

    /** Per-epoch SHAP contributors from FastAPI V2. Null when cognitive model did not run. */
    private List<Map<String, Object>> cognitiveExplanation;

    /** Per-epoch SHAP contributors from FastAPI V2 stress model. Null when stress did not run. */
    private List<Map<String, Object>> stressExplanation;
}

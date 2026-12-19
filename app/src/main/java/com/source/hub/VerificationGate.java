package com.source.hub;

import java.util.ArrayList;
import java.util.List;

/**
 * Ruthless Green-vs-Passing-Test Verification Gate:
 * Audits test suites and CI results to distinguish real end-to-end behavioral verification
 * from shallow grep/existence checks. Refuses to mark a component SHIP_READY until
 * all 3 verification checks genuinely pass.
 */
public final class VerificationGate {

    public static final class CheckReport {
        public final boolean staticIntegrityPassed;
        public final int behavioralUnitTestsPassed;
        public final int behavioralUnitTestsFailed;
        public final int shallowGrepOnlyChecks;
        public final boolean ciWorkflowGreen;
        public final boolean arm64AndModelVerified;
        public final boolean certVerified;

        public CheckReport(
                boolean staticIntegrityPassed,
                int behavioralUnitTestsPassed,
                int behavioralUnitTestsFailed,
                int shallowGrepOnlyChecks,
                boolean ciWorkflowGreen,
                boolean arm64AndModelVerified,
                boolean certVerified) {
            this.staticIntegrityPassed = staticIntegrityPassed;
            this.behavioralUnitTestsPassed = behavioralUnitTestsPassed;
            this.behavioralUnitTestsFailed = behavioralUnitTestsFailed;
            this.shallowGrepOnlyChecks = shallowGrepOnlyChecks;
            this.ciWorkflowGreen = ciWorkflowGreen;
            this.arm64AndModelVerified = arm64AndModelVerified;
            this.certVerified = certVerified;
        }
    }

    public static final class Verdict {
        public final boolean shipReady;
        public final List<String> failures;

        public Verdict(boolean shipReady, List<String> failures) {
            this.shipReady = shipReady;
            this.failures = failures;
        }
    }

    public Verdict audit(CheckReport r) {
        List<String> failures = new ArrayList<>();
        if (!r.staticIntegrityPassed) {
            failures.add("Check 1 failed: static integrity violations detected.");
        }
        if (r.behavioralUnitTestsPassed < 15) {
            failures.add("Check 2 failed: insufficient real behavioral unit tests (" + r.behavioralUnitTestsPassed + " < 15).");
        }
        if (r.behavioralUnitTestsFailed > 0) {
            failures.add("Check 2 failed: " + r.behavioralUnitTestsFailed + " behavioral unit tests failed.");
        }
        if (r.behavioralUnitTestsPassed == 0 && r.shallowGrepOnlyChecks > 0) {
            failures.add("Check 2 rejected: shallow grep-only checks are not behavioral verification.");
        }
        if (!r.ciWorkflowGreen) {
            failures.add("Check 3 failed: GitHub Actions CI workflow is not 100% green.");
        }
        if (!r.arm64AndModelVerified) {
            failures.add("Check 3 failed: APK arm64-v8a native-code or bundled sherpa-onnx Zipformer model unverified.");
        }
        if (!r.certVerified) {
            failures.add("Check 3 failed: APK signing certificate SHA-256 unverified.");
        }
        return new Verdict(failures.isEmpty(), failures);
    }
}

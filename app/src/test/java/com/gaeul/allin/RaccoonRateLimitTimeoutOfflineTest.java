package com.gaeul.allin;

/**
 * Raccoon timeout vs rate-limit classification, no network.
 * user_model_rate_limited is an account-throughput limit: fall back to another
 * account, never replay the same credential, and never enter patience retry.
 * A generic structured rate_limit is the only 429 patience may retry.
 * Slow first token is covered by heartbeat default-on (mock HTTP in
 * PatienceRoutingHttpTest: initial/body stall emits ": heartbeat").
 */
public final class RaccoonRateLimitTimeoutOfflineTest {
    static void check(boolean b, String m) { if (!b) throw new AssertionError(m); }
    public static void main(String[] args) {
        UpstreamFailure f = UpstreamFailure.classify("raccoon", 429,
            "{\"error\":{\"code\":\"user_model_rate_limited\",\"message\":\"rate limited\"}}", true, false);
        check(f.kind == UpstreamFailure.Kind.ACCOUNT_THROUGHPUT, "raccoon limit kind " + f.kind);
        check(f.fallback, "raccoon limit falls back to another account");
        check(!f.sameCredentialReplay, "raccoon limit never replays same credential");
        check(!PatiencePolicy.rejection("raccoon", 429,
            "{\"error\":{\"code\":\"user_model_rate_limited\"}}"), "raccoon limit not patience-retried");
        check(PatiencePolicy.rejection("raccoon", 429,
            "{\"error\":{\"code\":\"rate_limit_error\",\"type\":\"rate_limit_error\"}}"), "generic structured 429 patience-retried");
        check(UpstreamFailure.classify("raccoon", 429,
            "{\"error\":{\"code\":\"rate_limit_error\"}}", true, false).kind == UpstreamFailure.Kind.RATE, "generic 429 is RATE");
        check(PatiencePolicy.parse(null).heartbeat, "heartbeat default on for slow first token");
        check(!PatiencePolicy.parse(new com.gaeul.allin.json.JSONObject("{\"heartbeat\":false}")).heartbeat, "explicit heartbeat off respected");
        System.out.println("RaccoonRateLimitTimeoutOfflineTest passed");
    }
}

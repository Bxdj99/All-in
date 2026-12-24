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
        // 1000007 points exhausted is per-account quota: fall back to another
        // account (pool alternation otherwise fails every other request).
        UpstreamFailure q = UpstreamFailure.classify("raccoon", 400,
            "{\"error\":{\"code\":1000007,\"message\":\"积分余额不足，请充值后重试\"}}", true, false);
        check(q.kind == UpstreamFailure.Kind.QUOTA, "1000007 is QUOTA " + q.kind);
        check(q.fallback && !q.sameCredentialReplay, "1000007 falls back, no same replay");
        check(GatewayServer.isRaccoonAccountRefusal(400,
            new com.gaeul.allin.json.JSONObject("{\"error\":{\"code\":1000007,\"message\":\"积分余额不足\"}}"),
            "积分余额不足"), "1000007 account refusal");
        check(!GatewayServer.isRaccoonAccountRefusal(400,
            new com.gaeul.allin.json.JSONObject("{\"error\":{\"code\":\"invalid_request\"}}"),
            "bad request"), "generic 400 not account refusal");
        check(PatiencePolicy.parse(null).heartbeat, "heartbeat default on for slow first token");
        check(!PatiencePolicy.parse(new com.gaeul.allin.json.JSONObject("{\"heartbeat\":false}")).heartbeat, "explicit heartbeat off respected");
        System.out.println("RaccoonRateLimitTimeoutOfflineTest passed");
    }
}

package payments.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import payments.bridge.PaymentEvent.Type;

class StripeEventMapperTest {

    private final StripeEventMapper mapper = new StripeEventMapper();

    @Test
    void mapsAnApprovedPayment() {
        String body = event("payment_intent.succeeded",
                "{'id':'pi_1','amount':2500,'amount_received':2500,'currency':'usd'}");

        assertEquals(Optional.of(new PaymentEvent("evt_1", "stripe", Type.APPROVED, "pi_1", 2500, "USD")),
                mapper.map(body));
    }

    @Test
    void mapsADeclinedPayment() {
        String body = event("payment_intent.payment_failed",
                "{'id':'pi_1','amount':2500,'amount_received':0,'currency':'usd'}");

        assertEquals(Optional.of(new PaymentEvent("evt_1", "stripe", Type.FAILED, "pi_1", 2500, "USD")),
                mapper.map(body));
    }

    @Test
    void mapsARefundToItsPayment() {
        assertEquals(Optional.of(new PaymentEvent("evt_1", "stripe", Type.REFUNDED, "pi_1", 1000, "USD")),
                mapper.map(event("refund.created", refund("succeeded"))));
    }

    @Test
    void ignoresAPendingRefund() {
        assertEquals(Optional.empty(), mapper.map(event("refund.created", refund("pending"))));
    }

    @Test
    void ignoresOtherEvents() {
        assertEquals(Optional.empty(), mapper.map(event("customer.created", "{'id':'cus_1'}")));
    }

    @Test
    void rejectsAnIncompleteEvent() {
        String withoutAmount = event("payment_intent.succeeded", "{'id':'pi_1','currency':'usd'}");

        assertThrows(IllegalArgumentException.class, () -> mapper.map(withoutAmount));
        assertThrows(IllegalArgumentException.class, () -> mapper.map("not json"));
    }

    private static String refund(String status) {
        return "{'id':'re_1','payment_intent':'pi_1','amount':1000,'currency':'usd','status':'" + status + "'}";
    }

    private static String event(String type, String object) {
        return ("{'id':'evt_1','type':'" + type + "','data':{'object':" + object + "}}").replace('\'', '"');
    }
}

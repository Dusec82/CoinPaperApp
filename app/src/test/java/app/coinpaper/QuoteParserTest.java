package app.coinpaper;

import org.json.JSONException;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public final class QuoteParserTest {
    private static final long BASE_TIME_MS = 1_700_000_000_000L;

    @Test
    public void coinGeckoFiltersDurationAndComputesChange() throws Exception {
        String json = "{\"prices\":["
                + "[" + (BASE_TIME_MS - 2 * 60 * 60 * 1000L) + ",80],"
                + "[" + (BASE_TIME_MS - 60 * 60 * 1000L) + ",100],"
                + "[" + BASE_TIME_MS + ",120]]}";

        QuoteParser.Coin coin = QuoteParser.parseCoinGecko(
                json,
                CoinPaperSettings.RANGES[0]
        );

        assertEquals(120d, coin.price, 0.0001d);
        assertEquals(20d, coin.change, 0.0001d);
        assertEquals(2, coin.trend.length);
        assertEquals(100d, coin.trend[0], 0.0001d);
        assertEquals("CoinGecko", coin.source);
        assertEquals(json, coin.response);
    }

    @Test
    public void coinbaseSortsCandlesBeforeComputingTrend() throws Exception {
        long latest = BASE_TIME_MS / 1000L;
        String json = "[["
                + latest + ",120,135,125,130,10],[" + (latest - 1800)
                + ",95,105,96,100,12],[" + (latest - 900)
                + ",105,115,110,110,14]]";

        QuoteParser.Coin coin = QuoteParser.parseCoinbase(
                json,
                CoinPaperSettings.RANGES[0]
        );

        assertEquals(130d, coin.price, 0.0001d);
        assertEquals(30d, coin.change, 0.0001d);
        assertEquals(3, coin.trend.length);
        assertEquals(100d, coin.trend[0], 0.0001d);
        assertEquals(110d, coin.trend[1], 0.0001d);
        assertEquals("Coinbase", coin.source);
    }

    @Test
    public void cachedCoinUsesItsSavedSource() throws Exception {
        long latest = BASE_TIME_MS / 1000L;
        String coinbaseJson = "[["
                + (latest - 60) + ",9,11,10,10,1],[" + latest
                + ",11,13,12,12,1]]";

        QuoteParser.Coin fromCoinbase = QuoteParser.parseCachedCoin(
                coinbaseJson,
                CoinPaperSettings.RANGES[0],
                "Coinbase"
        );
        QuoteParser.Coin fromCoinGecko = QuoteParser.parseCachedCoin(
                "{\"prices\":[[" + (BASE_TIME_MS - 60000) + ",10],["
                        + BASE_TIME_MS + ",11]]}",
                CoinPaperSettings.RANGES[0],
                "CoinGecko"
        );

        assertEquals("Coinbase", fromCoinbase.source);
        assertEquals(12d, fromCoinbase.price, 0.0001d);
        assertEquals("CoinGecko", fromCoinGecko.source);
        assertEquals(11d, fromCoinGecko.price, 0.0001d);
    }

    @Test
    public void malformedOrNonPositiveDataIsRejected() {
        assertThrows(JSONException.class, () -> QuoteParser.parseCoinGecko(
                "{\"prices\":[[1700000000000,10]]}",
                CoinPaperSettings.RANGES[0]
        ));
        assertThrows(JSONException.class, () -> QuoteParser.parseCoinGecko(
                "{\"prices\":[[1700000000000,10],[1700000001000,0]]}",
                CoinPaperSettings.RANGES[0]
        ));
        assertThrows(JSONException.class, () -> QuoteParser.parseCoinbase(
                "[[1700000000,0,10,5,-1,1],[1700000060,10,12,11,11,1]]",
                CoinPaperSettings.RANGES[0]
        ));
        assertThrows(JSONException.class, () -> QuoteParser.parseCoinbase(
                "not json",
                CoinPaperSettings.RANGES[0]
        ));
    }
}

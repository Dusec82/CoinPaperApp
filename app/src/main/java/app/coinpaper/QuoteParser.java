package app.coinpaper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.Comparator;

final class QuoteParser {
    private QuoteParser() {
    }

    static Coin parseCachedCoin(String response, CoinPaperSettings.TimeRange range, String source)
            throws JSONException {
        if ("Coinbase".equals(source)) {
            return parseCoinbase(response, range);
        }
        return parseCoinGecko(response, range);
    }

    static Coin parseCoinGecko(String response, CoinPaperSettings.TimeRange range)
            throws JSONException {
        JSONArray prices = new JSONObject(response).getJSONArray("prices");
        if (prices.length() < 2) {
            throw new JSONException("Not enough price points");
        }

        long latestTimestamp = prices.getJSONArray(prices.length() - 1).getLong(0);
        long cutoff = latestTimestamp - range.durationMs;
        double[] values = new double[prices.length()];
        int count = 0;
        for (int index = 0; index < prices.length(); index++) {
            JSONArray point = prices.getJSONArray(index);
            if (point.getLong(0) < cutoff) {
                continue;
            }
            double value = point.getDouble(1);
            if (!isFinite(value) || value <= 0d) {
                throw new JSONException("Invalid price");
            }
            values[count++] = value;
        }
        return createCoin(values, count, "CoinGecko", response);
    }

    static Coin parseCoinbase(String response, CoinPaperSettings.TimeRange range)
            throws JSONException {
        JSONArray candles = new JSONArray(response);
        if (candles.length() < 2) {
            throw new JSONException("Not enough price points");
        }

        double[][] points = new double[candles.length()][2];
        for (int index = 0; index < candles.length(); index++) {
            JSONArray candle = candles.getJSONArray(index);
            points[index][0] = candle.getLong(0);
            points[index][1] = candle.getDouble(4);
        }
        Arrays.sort(points, new Comparator<double[]>() {
            @Override
            public int compare(double[] left, double[] right) {
                return Double.compare(left[0], right[0]);
            }
        });

        long latestTimestamp = (long) points[points.length - 1][0] * 1000L;
        long cutoff = latestTimestamp - range.durationMs;
        double[] values = new double[points.length];
        int count = 0;
        for (double[] point : points) {
            long timestamp = (long) point[0] * 1000L;
            if (timestamp < cutoff) {
                continue;
            }
            if (!isFinite(point[1]) || point[1] <= 0d) {
                throw new JSONException("Invalid price");
            }
            values[count++] = point[1];
        }
        return createCoin(values, count, "Coinbase", response);
    }

    private static Coin createCoin(
            double[] values,
            int count,
            String source,
            String response
    ) throws JSONException {
        if (count < 2 || values[0] <= 0d) {
            throw new JSONException("Incomplete price history");
        }

        double[] trend = Arrays.copyOf(values, count);
        double price = trend[count - 1];
        double change = (price - trend[0]) / trend[0] * 100d;
        return new Coin(price, change, trend, source, response);
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    static final class Coin {
        final double price;
        final double change;
        final double[] trend;
        final String source;
        final String response;

        Coin(double price, double change, double[] trend, String source, String response) {
            this.price = price;
            this.change = change;
            this.trend = trend;
            this.source = source;
            this.response = response;
        }
    }
}

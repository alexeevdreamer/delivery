package microarch.delivery;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app")
public class ApplicationProperties {

    private final Grpc grpc = new Grpc();
    private final Kafka kafka = new Kafka();

    public Grpc getGrpc() {
        return grpc;
    }

    public Kafka getKafka() {
        return kafka;
    }

    public static class Grpc {
        private final GeoService geoService = new GeoService();

        public GeoService getGeoService() {
            return geoService;
        }

        public static class GeoService {
            private String host;
            private int port;
            private long timeoutMillis = 2000;

            public String getHost() {
                return host;
            }

            public void setHost(String host) {
                this.host = host;
            }

            public int getPort() {
                return port;
            }

            public void setPort(int port) {
                this.port = port;
            }

            public long getTimeoutMillis() {
                return timeoutMillis;
            }

            public void setTimeoutMillis(long timeoutMillis) {
                this.timeoutMillis = timeoutMillis;
            }
        }
    }

    public static class Kafka {
        private String orderEventsTopic;
        private String basketEventsTopic;
        private long publishTimeoutMillis = 10000;

        public long getPublishTimeoutMillis() {
            return publishTimeoutMillis;
        }

        public void setPublishTimeoutMillis(long publishTimeoutMillis) {
            this.publishTimeoutMillis = publishTimeoutMillis;
        }

        public String getOrderEventsTopic() {
            return orderEventsTopic;
        }

        public void setOrderEventsTopic(String orderEventsTopic) {
            this.orderEventsTopic = orderEventsTopic;
        }

        public String getBasketEventsTopic() {
            return basketEventsTopic;
        }

        public void setBasketEventsTopic(String basketEventsTopic) {
            this.basketEventsTopic = basketEventsTopic;
        }
    }
}

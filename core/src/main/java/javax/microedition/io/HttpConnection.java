package javax.microedition.io;

import java.io.IOException;

public interface HttpConnection extends ContentConnection {
    String HEAD = "HEAD", GET = "GET", POST = "POST";
    int HTTP_OK = 200, HTTP_CREATED = 201, HTTP_ACCEPTED = 202, HTTP_NO_CONTENT = 204,
            HTTP_MOVED_PERM = 301, HTTP_MOVED_TEMP = 302, HTTP_SEE_OTHER = 303, HTTP_NOT_MODIFIED = 304,
            HTTP_BAD_REQUEST = 400, HTTP_UNAUTHORIZED = 401, HTTP_FORBIDDEN = 403, HTTP_NOT_FOUND = 404,
            HTTP_INTERNAL_ERROR = 500, HTTP_NOT_IMPLEMENTED = 501, HTTP_BAD_GATEWAY = 502,
            HTTP_UNAVAILABLE = 503, HTTP_GATEWAY_TIMEOUT = 504;

    String getURL();

    String getProtocol();

    String getHost();

    String getFile();

    String getRef();

    String getQuery();

    int getPort();

    String getRequestMethod();

    void setRequestMethod(String method) throws IOException;

    String getRequestProperty(String key);

    void setRequestProperty(String key, String value) throws IOException;

    int getResponseCode() throws IOException;

    String getResponseMessage() throws IOException;

    long getExpiration() throws IOException;

    long getDate() throws IOException;

    long getLastModified() throws IOException;

    String getHeaderField(String name) throws IOException;

    int getHeaderFieldInt(String name, int def) throws IOException;

    long getHeaderFieldDate(String name, long def) throws IOException;

    String getHeaderField(int n) throws IOException;

    String getHeaderFieldKey(int n) throws IOException;
}

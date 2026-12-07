package com.uptimeops.platform.config;

import java.net.URI;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Locale;

public final class PublicWebsitePolicy {

    private PublicWebsitePolicy() {}

    public static URI validateUrl(String value) {

        if (value == null || value.isBlank()
                || value.length() > 1000) {
            throw new IllegalArgumentException(
                    "Website URL is required");
        }

        URI uri = URI.create(value);

        String host = uri.getHost();

        if (!"https".equalsIgnoreCase(uri.getScheme())
                || host == null
                || uri.getUserInfo() != null
                || uri.getFragment() != null
                || (uri.getPort() != -1
                    && uri.getPort() != 443)) {

            throw new IllegalArgumentException(
                    "Only public HTTPS websites on port 443 are supported");
        }

        host = host.toLowerCase(Locale.ROOT);

        // DNS hostnames only; no raw IP addresses.
        if (!host.matches(
                "(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z][a-z0-9-]{1,62}")
                || host.endsWith(".local")
                || host.endsWith(".localhost")
                || host.endsWith(".internal")
                || host.endsWith(".lan")
                || host.endsWith(".home")
                || host.endsWith(".test")
                || host.endsWith(".invalid")) {

            throw new IllegalArgumentException(
                    "A public DNS hostname is required");
        }

        return uri;
    }

    public static InetAddress[] resolvePublicAddresses(
        String host) throws UnknownHostException {

    InetAddress[] addresses =
            InetAddress.getAllByName(host);

    java.util.List<InetAddress> safeAddresses =
            new java.util.ArrayList<>();

    for (InetAddress address : addresses) {

        // Skip IPv6 addresses for now.
        if (address.getAddress().length != 4) {
            continue;
        }

        // Reject restricted IPv4 destinations.
        if (!isPublicAddress(address)) {

            throw new UnknownHostException(
                    "Restricted network destination");
        }

        safeAddresses.add(address);
    }

    if (safeAddresses.isEmpty()) {

        throw new UnknownHostException(
                "No supported public IPv4 addresses available");
    }

    return safeAddresses.toArray(new InetAddress[0]);
}

    public static boolean isPublicAddress(
            InetAddress address) {

        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {

            return false;
        }

        byte[] bytes = address.getAddress();

        // Conservative initial policy: public IPv4 only.
        if (bytes.length != 4) {
            return false;
        }

        int a = bytes[0] & 255;
        int b = bytes[1] & 255;
        int c = bytes[2] & 255;

        return !(a == 0
                || a == 10
                || a == 127
                || a >= 224
                || (a == 100 && b >= 64 && b <= 127)
                || (a == 169 && b == 254)
                || (a == 172 && b >= 16 && b <= 31)
                || (a == 192 && b == 168)
                || (a == 192 && b == 0 && (c == 0 || c == 2))
                || (a == 192 && b == 88 && c == 99)
                || (a == 198 && (b == 18 || b == 19))
                || (a == 198 && b == 51 && c == 100)
                || (a == 203 && b == 0 && c == 113));
    }
}

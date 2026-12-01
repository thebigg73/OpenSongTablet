package com.garethevans.church.opensongtablet.openchords;

import androidx.annotation.NonNull;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

public class AuthInterceptor implements Interceptor {

    // volatile as this is used on the network threads but can be changed from another thread
    private volatile String authToken;

    public AuthInterceptor(String authToken) {
        this.authToken = authToken;
    }

    @NonNull
    @Override
    public Response intercept(Chain chain) throws IOException {
        Request originalRequest = chain.request();
        String token = authToken;

        // Don't send a token we don't have ("notset" is what we store before the first login),
        // don't replace an Authorization header that was set on purpose,
        // and never send an (old) token with the login request itself
        boolean isLogin = originalRequest.url().encodedPath().endsWith("/login");
        if (isLogin || token == null || token.isEmpty() || token.equals("notset") ||
                originalRequest.header("Authorization") != null) {
            return chain.proceed(originalRequest);
        }

        Request modifiedRequest = originalRequest.newBuilder()
                .header("Authorization", "Bearer " + token) // Add the Authorization header
                .build();
        return chain.proceed(modifiedRequest);
    }

    @SuppressWarnings("unused")
    public void setAuthToken(String authToken) {
        this.authToken = authToken;
    }
}
/*
package com.garethevans.church.opensongtablet.openchords;

import androidx.annotation.NonNull;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

public class AuthInterceptor implements Interceptor {

    // volatile as this is used on the network threads but can be changed from another thread
    private volatile String authToken;

    public AuthInterceptor(String authToken) {
        this.authToken = authToken;
    }

    @NonNull
    @Override
    public Response intercept(Chain chain) throws IOException {
        Request originalRequest = chain.request();
        String token = authToken;

        // Don't send a token we don't have ("notset" is what we store before the first login),
        // and don't replace an Authorization header that was set on purpose
        if (token == null || token.isEmpty() || token.equals("notset") ||
                originalRequest.header("Authorization") != null) {
            return chain.proceed(originalRequest);
        }

        Request modifiedRequest = originalRequest.newBuilder()
                .header("Authorization", "Bearer " + token) // Add the Authorization header
                .build();
        return chain.proceed(modifiedRequest);
    }

    @SuppressWarnings("unused")
    public void setAuthToken(String authToken) {
        this.authToken = authToken;
    }
}
*/

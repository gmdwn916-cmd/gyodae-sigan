package com.hyeongju.routineapp;

import android.app.Activity;
import android.content.Intent;
import android.content.IntentSender;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.Scope;

import java.util.Collections;

// 구글 드라이브 연동용 로그인 다리(2026-12-22). 앱이 만든 파일만 다루는
// 권한(drive.file)의 접근 토큰만 받아서 JS에 넘김 — 드라이브 업로드 자체(REST
// 호출)와 일정 계산은 전부 JS가 함(근무 계산을 네이티브에 안 두는 원칙).
// 토큰은 약 1시간짜리라 JS가 올리기 직전마다 getToken(silent)을 다시 부름 —
// 이미 허락된 계정이면 화면 없이 바로 새 토큰이 나옴.
@CapacitorPlugin(name = "DriveAuth")
public class DriveAuthPlugin extends Plugin {
    private static final String DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file";

    private void authorize(final PluginCall call, final boolean interactive) {
        try {
            AuthorizationRequest request = AuthorizationRequest.builder()
                .setRequestedScopes(Collections.singletonList(new Scope(DRIVE_FILE_SCOPE)))
                .build();
            Identity.getAuthorizationClient(getActivity())
                .authorize(request)
                .addOnSuccessListener(result -> {
                    if (result.hasResolution()) {
                        if (!interactive) {
                            call.reject("needs_consent");
                            return;
                        }
                        try {
                            IntentSender sender = result.getPendingIntent().getIntentSender();
                            Intent launch = new Intent(ActivityResultContracts.StartIntentSenderForResult.ACTION_INTENT_SENDER_REQUEST)
                                .putExtra(ActivityResultContracts.StartIntentSenderForResult.EXTRA_INTENT_SENDER_REQUEST,
                                    new IntentSenderRequest.Builder(sender).build());
                            startActivityForResult(call, launch, "consentResult");
                        } catch (Throwable t) {
                            call.reject("consent_launch_failed: " + t.getMessage());
                        }
                    } else {
                        resolveToken(call, result);
                    }
                })
                .addOnFailureListener(e -> call.reject("authorize_failed: " + e.getMessage()));
        } catch (Throwable t) {
            call.reject("authorize_error: " + t.getMessage());
        }
    }

    private void resolveToken(PluginCall call, AuthorizationResult result) {
        String token = result.getAccessToken();
        if (token == null) {
            call.reject("no_token");
            return;
        }
        JSObject ret = new JSObject();
        ret.put("accessToken", token);
        call.resolve(ret);
    }

    // 로그인(처음 한 번 허락 창이 뜰 수 있음)
    @PluginMethod
    public void signIn(PluginCall call) {
        authorize(call, true);
    }

    // 이미 허락한 계정이면 화면 없이 토큰만(아니면 needs_consent로 거절)
    @PluginMethod
    public void getToken(PluginCall call) {
        authorize(call, false);
    }

    @ActivityCallback
    private void consentResult(PluginCall call, ActivityResult activityResult) {
        if (call == null) return;
        if (activityResult.getResultCode() != Activity.RESULT_OK || activityResult.getData() == null) {
            call.reject("cancelled");
            return;
        }
        try {
            AuthorizationResult result = Identity.getAuthorizationClient(getActivity())
                .getAuthorizationResultFromIntent(activityResult.getData());
            resolveToken(call, result);
        } catch (Throwable t) {
            call.reject("consent_failed: " + t.getMessage());
        }
    }
}

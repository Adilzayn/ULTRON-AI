package com.ultron.ai;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.PermissionRequest;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.widget.Toast;

import org.json.JSONObject;
import java.util.ArrayList;

public class MainActivity extends Activity {

    private WebView webView;
    private SpeechRecognizer speechRecognizer;
    private boolean continuousListening = false;
    private boolean isListening = false;
    private boolean audioPlaybackActive = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private void sendResultToWeb(String text) {
        if (webView != null) {
            String safeText = JSONObject.quote(text);
            webView.evaluateJavascript(
                "if(window.onNativeSpeechResult){window.onNativeSpeechResult(" + safeText + ");}",
                null
            );
        }
    }

    private class VoiceBridge {
        @JavascriptInterface
        public void startListening(boolean continuous) {
            runOnUiThread(() -> {
                continuousListening = continuous;
                startNativeRecognition();
            });
        }

        @JavascriptInterface
        public void stopListening() {
            runOnUiThread(() -> {
                continuousListening = false;
                if (speechRecognizer != null && isListening) {
                    speechRecognizer.cancel();
                    isListening = false;
                }
            });
        }

        @JavascriptInterface
        public void pauseForAudio() {
            runOnUiThread(() -> {
                audioPlaybackActive = true;
                if (speechRecognizer != null) {
                    speechRecognizer.cancel();
                    isListening = false;
                }
            });
        }

        @JavascriptInterface
        public void resumeAfterAudio() {
            runOnUiThread(() -> {
                audioPlaybackActive = false;
                if (continuousListening && !audioPlaybackActive) {
                    startNativeRecognition();
                }
            });
        }

        @JavascriptInterface
        public void openApp(String appName) {
            runOnUiThread(() -> {
                if (appName == null) return;
                String name = appName.toLowerCase().trim();
                String packageName = "";

                if (name.contains("instagram")) {
                    packageName = "com.instagram.android";
                } else if (name.contains("whatsapp")) {
                    packageName = "com.whatsapp";
                } else if (name.contains("youtube")) {
                    packageName = "com.google.android.youtube";
                } else if (name.contains("chrome")) {
                    packageName = "com.android.chrome";
                }

                if (packageName.isEmpty()) {
                    Toast.makeText(MainActivity.this, "App not supported", Toast.LENGTH_SHORT).show();
                    return;
                }

                Intent launchIntent = getPackageManager().getLaunchIntentForPackage(packageName);
                if (launchIntent != null) {
                    startActivity(launchIntent);
                } else {
                    Toast.makeText(MainActivity.this, "App not installed", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void startNativeRecognition() {
        if (isFinishing() || audioPlaybackActive || (!continuousListening && isListening)) return;

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Microphone permission required",
                Toast.LENGTH_LONG).show();
            return;
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            sendResultToWeb("__NOT_AVAILABLE__");
            return;
        }

        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
                speechRecognizer.setRecognitionListener(new RecognitionListener() {
                    @Override
                    public void onReadyForSpeech(Bundle params) {
                        isListening = true;
                    }

                    @Override public void onBeginningOfSpeech() {}
                    @Override public void onRmsChanged(float rmsdB) {}
                    @Override public void onBufferReceived(byte[] buffer) {}
                    @Override public void onEndOfSpeech() {
                        isListening = false;
                    }

                    @Override
                    public void onError(int error) {
                        isListening = false;
                        if (continuousListening && !audioPlaybackActive) {
                            handler.postDelayed(() -> startNativeRecognition(), 1000);
                        }
                    }

                    @Override
                    public void onResults(Bundle results) {
                        isListening = false;
                        ArrayList<String> matches =
                            results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);

                        if (matches != null && !matches.isEmpty()) {
                            sendResultToWeb(matches.get(0));
                        }

                        if (continuousListening && !audioPlaybackActive) {
                            handler.postDelayed(() -> startNativeRecognition(), 700);
                        }
                    }

                    @Override public void onPartialResults(Bundle partialResults) {}
                    @Override public void onEvent(int eventType, Bundle params) {}
                });
            }

            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN");
intent.putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);

            isListening = true;
            speechRecognizer.startListening(intent);

        } catch (Exception e) {
            isListening = false;
            sendResultToWeb("__ERROR__");
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        webView.addJavascriptInterface(new VoiceBridge(), "AndroidSpeech");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return !url.startsWith("https://ultron-ai-txoo.onrender.com");
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                runOnUiThread(() -> {
                    boolean trusted =
                        "ultron-ai-txoo.onrender.com".equals(request.getOrigin().getHost());

                    boolean audioRequested = false;
                    for (String resource : request.getResources()) {
                        if (resource.equals(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) {
                            audioRequested = true;
                        }
                    }

                    if (trusted && audioRequested &&
                        checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                        == PackageManager.PERMISSION_GRANTED) {
                        request.grant(new String[]{
                            PermissionRequest.RESOURCE_AUDIO_CAPTURE
                        });
                    } else {
                        request.deny();
                    }
                });
            }
        });

        webView.loadUrl("https://ultron-ai-txoo.onrender.com");
    }

    @Override
    protected void onDestroy() {
        continuousListening = false;
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
            speechRecognizer = null;
        }
        if (webView != null) {
            webView.removeJavascriptInterface("AndroidSpeech");
            webView.destroy();
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}

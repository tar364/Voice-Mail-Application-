package com.voicemail;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private TextToSpeech tts;
    private TextView status;
    private TextView To, Subject, Message;
    private int numberOfClicks;
    private boolean IsInitialVoiceFinshed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        IsInitialVoiceFinshed = false;

        tts = new TextToSpeech(MainActivity.this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = tts.setLanguage(Locale.US);
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Log.e("TTS", "This Language is not supported");
                }
                speak("Welcome to voice mail. Tell me the mail address to whom you want to send mail?");
                new Handler().postDelayed(() -> IsInitialVoiceFinshed = true, 6000);
            } else {
                Log.e("TTS", "Initialization Failed!");
            }
        });

        status = findViewById(R.id.status);
        To = findViewById(R.id.to);
        Subject = findViewById(R.id.subject);
        Message = findViewById(R.id.message);
        numberOfClicks = 0;
    }

    private void speak(String text) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, null);
        } else {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null);
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }

    public void layoutClicked(View view) {
        if (IsInitialVoiceFinshed) {
            numberOfClicks++;
            listen();
        }
    }

    private void listen() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Say something");

        try {
            startActivityForResult(i, 100);
        } catch (ActivityNotFoundException a) {
            speak("Your device doesn't support Speech Recognition");
        }
    }

    private void sendEmail() {
        new SendMail(MainActivity.this, To.getText().toString().trim(),
                Subject.getText().toString().trim(),
                Message.getText().toString().trim()) {
            @Override
            protected void onPostExecute(String result) {
                super.onPostExecute(result);

                if ("NO_INTERNET".equals(result)) {
                    status.setText("No internet. Tap anywhere to retry.");
                    speak("No internet connection. Tap anywhere to retry sending the mail.");
                }
            }
        }.execute();
    }

    private void exitFromApp() {
        finishAffinity();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == 100 && IsInitialVoiceFinshed) {
            IsInitialVoiceFinshed = false;

            if (resultCode == RESULT_OK && data != null) {
                ArrayList<String> result = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);

                if (result.get(0).equalsIgnoreCase("cancel")) {
                    speak("Cancelled!");
                    exitFromApp();
                } else {
                    switch (numberOfClicks) {
                        case 1:
                            String to = result.get(0).replaceAll("underscore", "_").replaceAll("\\s+", "") + "@gmail.com";
                            To.setText(to);
                            status.setText("Subject?");
                            speak("What should be the subject?");
                            break;
                        case 2:
                            Subject.setText(result.get(0));
                            status.setText("Message?");
                            speak("Give me message");
                            break;
                        case 3:
                            Message.setText(result.get(0));
                            status.setText("Your mail");
                            speak("Say yes or no");
                            break;
                        default:
                            if (result.get(0).equalsIgnoreCase("yes")) {
                                status.setText("Sending");
                                speak("Sending the mail");
                                sendEmail();
                            } else {
                                status.setText("Cancelled");
                                speak("Mail sending cancelled");
                            }
                    }
                }
            } else {
                switch (numberOfClicks) {
                    case 1:
                        speak("Whom you want to send mail?");
                        break;
                    case 2:
                        speak("What should be the subject?");
                        break;
                    case 3:
                        speak("Give me message");
                        break;
                    default:
                        speak("Say yes or no");
                        break;
                }
                numberOfClicks--;
            }

            IsInitialVoiceFinshed = true;
        }
    }
}

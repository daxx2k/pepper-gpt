package com.softbankrobotics.pepper.pepperGPT;
import android.app.*;
import android.widget.*;
import android.text.InputType;

/** Standby belongs to the conversation, never the robot power state. */
final class LiveSettings {
    static final String KEY="live_idle_minutes";
    static long timeout(Activity a){return Math.max(0,a.getSharedPreferences("PepperGPT_Prefs",0).getInt(KEY,5))*60000L;}
    static void attach(Activity a,LinearLayout column){
        if(column.findViewWithTag("pepper-live-settings")!=null)return;
        boolean it=LanguageSwitch.italian();
        Button button=new Button(a);button.setTag("pepper-live-settings");button.setText(it?"Standby conversazione":"Conversation standby");
        button.setOnClickListener(v->edit(a));column.addView(button,1,new LinearLayout.LayoutParams(-1,-2));
        CheckBox web=new CheckBox(a);web.setText(it?"Ricerca web per notizie e informazioni aggiornate":"Web search for news and up-to-date information");
        web.setChecked(a.getSharedPreferences("PepperGPT_Prefs",0).getBoolean(WebSearchProtocol.ENABLED,true));
        web.setOnCheckedChangeListener((v,enabled)->a.getSharedPreferences("PepperGPT_Prefs",0).edit().putBoolean(WebSearchProtocol.ENABLED,enabled).apply());
        column.addView(web,2,new LinearLayout.LayoutParams(-1,-2));
    }
    private static void edit(Activity a){
        boolean it=LanguageSwitch.italian();
        LinearLayout layout=new LinearLayout(a);layout.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(20*a.getResources().getDisplayMetrics().density);layout.setPadding(pad,pad,pad,pad);
        TextView title=new TextView(a);title.setText(it?"Minuti senza voce dell’utente (0 = disattivato)":"Minutes without user speech (0 = disabled)");layout.addView(title);
        EditText minutes=new EditText(a);minutes.setSingleLine();minutes.setInputType(InputType.TYPE_CLASS_NUMBER);
        minutes.setText(String.valueOf(a.getSharedPreferences("PepperGPT_Prefs",0).getInt(KEY,5)));minutes.setContentDescription(title.getText());layout.addView(minutes);
        TextView help=new TextView(a);help.setText(it?"Valore iniziale: 5 minuti. Si chiudono solo microfono e sessione GPT-Live; Pepper resta accesa. Premi Ascolta per riprendere. La voce di Pepper e la musica non azzerano il timer.":"Default: 5 minutes. Closes only the microphone and GPT-Live session; Pepper stays powered on. Press Listen to resume. Pepper’s speech and music do not reset the timer.");layout.addView(help);
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(it?"Standby conversazione":"Conversation standby").setView(layout)
            .setPositiveButton(it?"Salva":"Save",null).setNegativeButton(it?"Annulla":"Cancel",null).create();
        dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(view->{
            int value;try{value=Integer.parseInt(minutes.getText().toString().trim());}catch(NumberFormatException e){value=-1;}
            if(value<0||value>120){minutes.setError(it?"Inserisci da 0 a 120 minuti":"Enter 0 to 120 minutes");return;}
            a.getSharedPreferences("PepperGPT_Prefs",0).edit().putInt(KEY,value).apply();dialog.dismiss();
        }));dialog.show();
    }
}

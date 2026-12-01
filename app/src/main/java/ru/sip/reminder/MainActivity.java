package ru.sip.reminder;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private static final String PREFS="sip_reminders", KEY_ITEMS="items", CHANNEL_ID="sip_reminders";
    private static final int REQUEST_NOTIFICATIONS=701;
    private final int bg=Color.rgb(17,19,24), surface=Color.rgb(29,32,39), primary=Color.rgb(239,237,232), muted=Color.rgb(157,162,172), accent=Color.rgb(195,107,75);
    private final ArrayList<Item> items=new ArrayList<>();
    private LinearLayout root, content, nav;
    private int page=0;
    private String mainTitle="Мои напоминания", archiveTitle="Кладбище нерешённых дел";
    private String[] navNames={"Текучка","Летопись","Архив","Пропасть","Цех"};
    private final String[] categoryNames={"Личное","Работа","Дом","Здоровье","Покупки"};
    private final int[] palette={0xff6aa6d8,0xff78b88b,0xffd69a55,0xffb28bd4,0xffd47c87,0xff8c9aa8};
    private Calendar calendar=Calendar.getInstance();
    private Calendar selectedCalendarDay=Calendar.getInstance();
    private Item dragging;

    private static class Item {
        String id,title,description,kind,category,completedDate,completionHistory,emoji;
        long time,completedAt;
        boolean daily,archived;
        int color;
        Item(String id,String title,String description,long time) {
            this.id=id;this.title=title;this.description=description;this.time=time;
            kind="task";category="";completedDate="";completionHistory="[]";emoji="📌";color=0xff6aa6d8;
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(0);
        createNotificationChannel();load();requestNotificationPermission();
        for(Item i:items) if(i.kind.equals("task")&&!i.archived&&i.completedAt==0) schedule(i);
        render();
    }

    private void load() {
        android.content.SharedPreferences p=getSharedPreferences(PREFS,MODE_PRIVATE);
        mainTitle=p.getString("main_title","Мои напоминания");
        archiveTitle=p.getString("archive_title","Кладбище нерешённых дел");
        try {
            JSONArray a=new JSONArray(p.getString(KEY_ITEMS,"[]"));
            for(int n=0;n<a.length();n++) {
                JSONObject o=a.getJSONObject(n);
                Item i=new Item(o.getString("id"),o.optString("title",""),o.optString("description",""),o.optLong("time"));
                i.kind=o.optString("kind","task");i.daily=o.optBoolean("daily",false);i.archived=o.optBoolean("archived",false);
                i.category=o.optString("category","");i.emoji=o.optString("emoji","📌");i.color=o.optInt("color",palette[0]);i.completedDate=o.optString("completedDate","");
                i.completedAt=o.optLong("completedAt",0);i.completionHistory=o.optString("completionHistory","[]");items.add(i);
            }
        } catch(Exception ignored) {}
    }
    private void save() {
        JSONArray a=new JSONArray();
        try { for(Item i:items) {
            JSONObject o=new JSONObject();o.put("id",i.id);o.put("title",i.title);o.put("description",i.description);o.put("time",i.time);
            o.put("kind",i.kind);o.put("daily",i.daily);o.put("archived",i.archived);o.put("category",i.category);o.put("emoji",i.emoji);o.put("color",i.color);
            o.put("completedDate",i.completedDate);o.put("completedAt",i.completedAt);o.put("completionHistory",i.completionHistory);a.put(o);
        }}catch(Exception ignored){}
        getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString(KEY_ITEMS,a.toString()).putString("main_title",mainTitle).putString("archive_title",archiveTitle).apply();
    }

    private void render() {
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(bg);
        root.setPadding(dp(20),dp(18),dp(20),0);
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        nav=new LinearLayout(this);nav.setOrientation(LinearLayout.HORIZONTAL);nav.setGravity(Gravity.CENTER);
        nav.setPadding(0,dp(7),0,dp(7));nav.setBackgroundColor(bg);
        root.addView(nav,new LinearLayout.LayoutParams(-1,dp(62)));
        setContentView(root);
        root.setOnApplyWindowInsetsListener((view,insets)->{int bottom=Build.VERSION.SDK_INT>=30?insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom:insets.getSystemWindowInsetBottom();int top=Build.VERSION.SDK_INT>=30?insets.getInsets(android.view.WindowInsets.Type.statusBars()).top:insets.getSystemWindowInsetTop();root.setPadding(dp(20),dp(18)+top,dp(20),0);nav.setPadding(0,dp(7),0,dp(7)+bottom);ViewGroup.LayoutParams np=nav.getLayoutParams();np.height=dp(62)+bottom;nav.setLayoutParams(np);return insets;});
        root.requestApplyInsets();
        showPage();buildNav();
    }
    private void showPage() {
        content.removeAllViews();
        String heading=page==0?mainTitle:page==2?archiveTitle:page==1?"Летопись":page==3?"Пропасть":"Цех";
        TextView title=text(heading,26,primary,true);content.addView(title);
        TextView sub=text("СиП · Сейчасыч и Потомыч",12,muted,false);
        LinearLayout.LayoutParams sp=lp(-2,-2);sp.topMargin=dp(4);sp.bottomMargin=dp(16);content.addView(sub,sp);
        if(page==4){settingsPage();return;}
        if(page==1){calendarPage();return;}
        ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);
        content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(page==0||page==2) {
            TextView dragHint=text("Для сортировки удерживай значок ⠿ в правом верхнем углу карточки",11,muted,false);LinearLayout.LayoutParams dh=lp(-1,-2);dh.bottomMargin=dp(10);list.addView(dragHint,0,dh);
            boolean archived=page==2;
            int count=0,done=0;
            String today=dayKey(System.currentTimeMillis());
            for(Item i:items) if(i.kind.equals("task")&&!i.archived&&i.completedAt==0){count++;if(i.daily&&today.equals(i.completedDate))done++;}
            if(page==0) {
                TextView progress=text("Сегодня сделано: "+done+" из "+count,13,muted,true);
                LinearLayout.LayoutParams pp=lp(-1,-2);pp.bottomMargin=dp(12);list.addView(progress,pp);
            }
            boolean any=false;
            for(Item i:new ArrayList<>(items)) if(i.kind.equals("separator")&&i.archived==archived || i.kind.equals("task")&&i.archived==archived&&i.completedAt==0) {addCard(list,i);any=true;}
            if(!any) emptyState(list,archived?"Здесь пока пусто":"Пока ничего не запланировано");
            Button add=new Button(this);add.setText(archived?"＋ Добавить раздел":"＋ Добавить");add.setAllCaps(false);
            LinearLayout.LayoutParams ap=lp(-1,dp(50));ap.topMargin=dp(10);content.addView(add,ap);
            add.setOnClickListener(v->{if(archived)showSeparatorDialog(true,null);else new AlertDialog.Builder(this).setItems(new String[]{"Добавить дело","Добавить разделитель"},(d,w)->{if(w==0)showCreateDialog(null);else showSeparatorDialog(false,null);}).show();});
        } else if(page==3) {
            boolean any=false;
            ArrayList<Item> done=new ArrayList<>();
            for(Item i:items)if(i.kind.equals("task")&&i.completedAt>0)done.add(i);
            Collections.sort(done,(a,b)->Long.compare(b.completedAt,a.completedAt));
            for(Item i:done){addCard(list,i);any=true;}
            if(!any)emptyState(list,"Пока здесь нет завершённых дел");
        }
    }
    private void buildNav() {
        nav.removeAllViews();
        String[] icons={"☑","▦","▤","⌄","⚙"};
        for(int n=0;n<navNames.length;n++){
            final int index=n;LinearLayout cell=new LinearLayout(this);cell.setOrientation(LinearLayout.VERTICAL);cell.setGravity(Gravity.CENTER);
            TextView ic=text(icons[n],19,n==page?accent:muted,true);ic.setGravity(Gravity.CENTER);
            TextView label=text(navNames[n],10,n==page?primary:muted,n==page);label.setGravity(Gravity.CENTER);
            cell.addView(ic);cell.addView(label);
            cell.setOnClickListener(v->{page=index;showPage();buildNav();});
            nav.addView(cell,new LinearLayout.LayoutParams(0,-1,1));
        }
    }
    private void addCard(LinearLayout list,Item i) {
        if(i.kind.equals("separator")) {
            LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(dp(6),dp(10),dp(12),dp(10));
            TextView grip=text("⠿",22,muted,true);grip.setGravity(Gravity.CENTER);line.addView(grip,new LinearLayout.LayoutParams(dp(30),dp(40)));grip.setOnLongClickListener(v->{beginDrag(grip,i,line);return true;});
            View stripe=new View(this);stripe.setBackgroundColor(i.color);line.addView(stripe,new LinearLayout.LayoutParams(dp(4),dp(25)));
            TextView label=text(i.title,14,i.color,true);LinearLayout.LayoutParams t=lp(0,-2);t.weight=1;t.leftMargin=dp(10);line.addView(label,t);
            TextView edit=text("⋯",23,muted,true);line.addView(edit);edit.setOnClickListener(v->separatorActions(i));
            line.setTag(i);line.setOnDragListener((view,event)->handleDrop(view,event));
            LinearLayout.LayoutParams p=lp(-1,-2);p.bottomMargin=dp(8);list.addView(line,p);return;
        }
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.HORIZONTAL);card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(12),dp(12),dp(10),dp(12));card.setBackground(round(surface,14));
        TextView emoji=text(i.emoji==null||i.emoji.isEmpty()?"📌":i.emoji,42,primary,false);emoji.setGravity(Gravity.CENTER);card.addView(emoji,new LinearLayout.LayoutParams(dp(56),dp(60)));emoji.setOnClickListener(v->chooseEmoji(i));emoji.setContentDescription("Изменить эмодзи");
        boolean isDone=i.daily&&dayKey(System.currentTimeMillis()).equals(i.completedDate);
        if(i.completedAt>0)isDone=true;
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,-2,1);bp.leftMargin=dp(10);bp.rightMargin=dp(6);card.addView(body,bp);
        TextView name=text(i.title,19,isDone?muted:primary,true);if(isDone)name.setPaintFlags(name.getPaintFlags()|16);body.addView(name);
        if(!i.description.isEmpty()){TextView desc=text(i.description,12,muted,false);desc.setMaxLines(2);LinearLayout.LayoutParams dp=lp(-1,-2);dp.topMargin=dp(2);body.addView(desc,dp);}
        TextView meta=text(i.completedAt>0?"✓ Завершено: "+formatDate(i.completedAt):(i.daily?"↻ Ежедневно · ":"◷ ")+formatDate(i.time),11,muted,false);LinearLayout.LayoutParams mp=lp(-1,-2);mp.topMargin=dp(5);body.addView(meta,mp);
        LinearLayout badges=new LinearLayout(this);badges.setOrientation(LinearLayout.HORIZONTAL);badges.setGravity(Gravity.CENTER_VERTICAL);LinearLayout.LayoutParams badgesP=lp(-2,-2);badgesP.topMargin=dp(5);body.addView(badges,badgesP);TextView typeBadge=text(i.daily?"ЕЖЕДНЕВНО":"РАЗОВОЕ",9,0xffd7dce5,true);typeBadge.setPadding(dp(7),dp(4),dp(7),dp(4));typeBadge.setBackground(round(0xff414956,20));badges.addView(typeBadge);if(!i.category.isEmpty()){TextView categoryBadge=text(i.category,9,i.color,true);categoryBadge.setPadding(dp(7),dp(4),dp(7),dp(4));categoryBadge.setBackground(round(0xff38323a,20));LinearLayout.LayoutParams catp=lp(-2,-2);catp.leftMargin=dp(5);badges.addView(categoryBadge,catp);}
        LinearLayout actions=new LinearLayout(this);actions.setOrientation(LinearLayout.VERTICAL);actions.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);card.addView(actions,new LinearLayout.LayoutParams(dp(52),-1));
        LinearLayout topActions=new LinearLayout(this);topActions.setOrientation(LinearLayout.HORIZONTAL);topActions.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);actions.addView(topActions,new LinearLayout.LayoutParams(-1,dp(40)));
        TextView grip=text("⠿",25,muted,true);grip.setGravity(Gravity.CENTER);topActions.addView(grip,new LinearLayout.LayoutParams(dp(28),dp(38)));grip.setOnLongClickListener(v->{beginDrag(grip,i,card);return true;});grip.setContentDescription("Перетащить дело");
        TextView more=text("⋮",25,muted,true);more.setGravity(Gravity.CENTER);topActions.addView(more,new LinearLayout.LayoutParams(dp(24),dp(38)));more.setOnClickListener(v->itemActions(i));more.setContentDescription("Редактировать дело");
        View spacer=new View(this);actions.addView(spacer,new LinearLayout.LayoutParams(1,0,1));
        CheckBox check=new CheckBox(this);android.graphics.drawable.StateListDrawable checkStates=new android.graphics.drawable.StateListDrawable();GradientDrawable checkedBox=new GradientDrawable();checkedBox.setShape(GradientDrawable.RECTANGLE);checkedBox.setCornerRadius(dp(5));checkedBox.setColor(0xff78b88b);GradientDrawable uncheckedBox=new GradientDrawable();uncheckedBox.setShape(GradientDrawable.RECTANGLE);uncheckedBox.setCornerRadius(dp(5));uncheckedBox.setColor(Color.TRANSPARENT);uncheckedBox.setStroke(dp(2),muted);checkStates.addState(new int[]{android.R.attr.state_checked},checkedBox);checkStates.addState(new int[]{},uncheckedBox);check.setButtonDrawable(checkStates);check.setButtonTintList(null);check.setChecked(isDone);check.setPadding(0,0,0,0);LinearLayout.LayoutParams checkP=new LinearLayout.LayoutParams(dp(30),dp(30));checkP.gravity=Gravity.RIGHT|Gravity.CENTER_VERTICAL;actions.addView(check,checkP);check.setOnClickListener(v->complete(i));check.setContentDescription("Отметить выполнение");
        card.setOnClickListener(v->showCreateDialog(i));
        card.setTag(i);card.setOnDragListener((view,event)->handleDrop(view,event));
        LinearLayout.LayoutParams p=lp(-1,-2);p.bottomMargin=dp(9);list.addView(card,p);
    }
    private void complete(Item i) {
        if(i.daily) {long now=System.currentTimeMillis();String today=dayKey(now);if(today.equals(i.completedDate)){i.completedDate="";}else{i.completedDate=today;try{JSONArray history=new JSONArray(i.completionHistory);history.put(now);i.completionHistory=history.toString();}catch(Exception ignored){}}save();showPage();}
        else {cancel(i);i.completedAt=System.currentTimeMillis();save();showPage();}
    }
    private void itemActions(Item i) {
        ArrayList<String> opts=new ArrayList<>();
        if(i.completedAt>0)opts.add("Вернуть в текучку");else if(i.archived)opts.add("Вернуть в текучку");else opts.add("В архив");
        opts.add("Изменить");opts.add("Удалить навсегда");
        new AlertDialog.Builder(this).setTitle(i.title).setItems(opts.toArray(new String[0]),(d,w)->{
            String s=opts.get(w);
            if(s.equals("В архив")){i.archived=true;cancel(i);save();showPage();}
            else if(s.equals("Вернуть в текучку")){i.archived=false;i.completedAt=0;i.completedDate="";if(i.time>System.currentTimeMillis())schedule(i);save();page=0;showPage();buildNav();}
            else if(s.equals("Изменить"))showCreateDialog(i);
            else new AlertDialog.Builder(this).setMessage("Удалить дело без возможности восстановления?").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(x,y)->{cancel(i);items.remove(i);save();showPage();}).show();
        }).show();
    }
    private void beginDrag(View handle,Item item,View shadowView) {dragging=item;ClipData data=ClipData.newPlainText("item",item.id);View.DragShadowBuilder shadow=new View.DragShadowBuilder(shadowView);if(Build.VERSION.SDK_INT>=24)handle.startDragAndDrop(data,shadow,item,0);else handle.startDrag(data,shadow,item,0);}
    private void showEmojiKeyboard(String current,java.util.function.Consumer<String> onPicked) {
        EditText input=new EditText(this);input.setSingleLine(true);input.setTextSize(30);input.setGravity(Gravity.CENTER);input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);input.setHint("Нажми 😀 на клавиатуре");input.setText(current==null?"":current);input.setSelection(input.getText().length());input.setPadding(dp(12),dp(10),dp(12),dp(10));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Вставить эмодзи с клавиатуры").setView(input).setNegativeButton("Отмена",null).setPositiveButton("Готово",(d,w)->{String value=input.getText().toString().trim();if(!value.isEmpty())onPicked.accept(value);}).create();
        dialog.setOnShowListener(d->{input.requestFocus();input.postDelayed(()->{android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(imm!=null)imm.showSoftInput(input,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);},180);});
        dialog.show();
    }
    private void chooseEmoji(Item item) {showEmojiKeyboard(item.emoji,(value)->{item.emoji=value;save();showPage();});}
    private boolean handleDrop(View targetView,DragEvent event) {
        if(event.getAction()==DragEvent.ACTION_DRAG_STARTED)return event.getLocalState() instanceof Item;
        if(event.getAction()==DragEvent.ACTION_DRAG_ENTERED&&targetView.getTag() instanceof Item){targetView.setBackground(round(0xff45404a,14));return true;}
        if(event.getAction()==DragEvent.ACTION_DRAG_EXITED&&targetView.getTag() instanceof Item){targetView.setBackground(round(surface,14));return true;}
        if(event.getAction()==DragEvent.ACTION_DROP&&event.getLocalState() instanceof Item&&targetView.getTag() instanceof Item) {
            Item source=(Item)event.getLocalState(),target=(Item)targetView.getTag();
            if(source!=target&&source.archived==target.archived) {
                int from=items.indexOf(source),to=items.indexOf(target);
                if(from>=0&&to>=0){boolean after=event.getY()>targetView.getHeight()/2f;items.remove(from);if(from<to)to--;if(after)to++;to=Math.max(0,Math.min(to,items.size()));items.add(to,source);save();showPage();}
            }
            dragging=null;return true;
        }
        if(event.getAction()==DragEvent.ACTION_DRAG_ENDED){if(targetView.getTag() instanceof Item)targetView.setBackground(round(surface,14));dragging=null;}
        return true;
    }

    private void showCreateDialog(Item edit) {
        Calendar selected=Calendar.getInstance();if(edit!=null)selected.setTimeInMillis(edit.time);else selected.add(Calendar.HOUR_OF_DAY,1);
        LinearLayout form=new LinearLayout(this);form.setPadding(dp(20),dp(5),dp(20),0);form.setOrientation(1);
        EditText title=field("Название дела");if(edit!=null)title.setText(edit.title);form.addView(title,lp(-1,dp(52)));
        EditText description=field("Описание (необязательно)");description.setMinLines(2);if(edit!=null)description.setText(edit.description);form.addView(description,lp(-1,dp(70)));
        final String[] chosenEmoji={edit==null?"📌":(edit.emoji==null?"📌":edit.emoji)};Button emojiButton=new Button(this);emojiButton.setAllCaps(false);emojiButton.setText("😀 Вставить эмодзи: "+chosenEmoji[0]);form.addView(emojiButton,lp(-1,dp(52)));emojiButton.setOnClickListener(v->showEmojiKeyboard(chosenEmoji[0],value->{chosenEmoji[0]=value;emojiButton.setText("😀 Эмодзи: "+value);}));
        CheckBox daily=new CheckBox(this);daily.setText("Повторять ежедневно");daily.setTextColor(primary);if(edit!=null)daily.setChecked(edit.daily);form.addView(daily);
        EditText category=field("Метка / категория (необязательно)");if(edit!=null)category.setText(edit.category);form.addView(category,lp(-1,dp(50)));
        Button color=new Button(this);color.setText("Выбрать цвет метки");color.setAllCaps(false);form.addView(color,lp(-1,dp(44)));
        final int[] chosen={edit==null?palette[0]:edit.color};
        color.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Цвет метки").setItems(new String[]{"Голубой","Зелёный","Оранжевый","Фиолетовый","Розовый","Серый"},(d,w)->{chosen[0]=palette[w];color.setText("Цвет выбран ✓");}).show());
        Button date=new Button(this);date.setAllCaps(false);updateDate(date,selected);form.addView(date,lp(-1,dp(45)));
        date.setOnClickListener(v->new DatePickerDialog(this,(dp,y,m,day)->{selected.set(y,m,day);new TimePickerDialog(this,(tp,h,min)->{selected.set(Calendar.HOUR_OF_DAY,h);selected.set(Calendar.MINUTE,min);updateDate(date,selected);},selected.get(Calendar.HOUR_OF_DAY),selected.get(Calendar.MINUTE),true).show();},selected.get(Calendar.YEAR),selected.get(Calendar.MONTH),selected.get(Calendar.DAY_OF_MONTH)).show());
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(edit==null?"Новое дело":"Изменить дело").setView(form).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null).create();
        dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(b->{
            String name=title.getText().toString().trim();if(name.isEmpty()){title.setError("Укажи название");return;}
            if(edit==null){Item i=new Item(UUID.randomUUID().toString(),name,description.getText().toString().trim(),selected.getTimeInMillis());i.daily=daily.isChecked();i.category=category.getText().toString().trim();i.emoji=chosenEmoji[0];i.color=chosen[0];items.add(i);}
            else {cancel(edit);edit.title=name;edit.description=description.getText().toString().trim();edit.time=selected.getTimeInMillis();edit.daily=daily.isChecked();edit.category=category.getText().toString().trim();edit.emoji=chosenEmoji[0];edit.color=chosen[0];edit.completedAt=0;edit.completedDate="";schedule(edit);}
            save();askForExactAlarmAccessIfNeeded();dialog.dismiss();showPage();
        }));dialog.show();
    }
    private void showSeparatorDialog(boolean archived,Item edit) {
        LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setPadding(dp(20),dp(8),dp(20),0);
        EditText label=field("Название разделителя");if(edit!=null)label.setText(edit.title);form.addView(label,lp(-1,dp(52)));
        final int[] chosen={edit==null?palette[0]:edit.color};
        Button color=new Button(this);color.setAllCaps(false);color.setText("Выбрать цвет");form.addView(color,lp(-1,dp(46)));
        color.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Цвет разделителя").setItems(new String[]{"Голубой","Зелёный","Оранжевый","Фиолетовый","Розовый","Серый"},(d,w)->{chosen[0]=palette[w];color.setText("Цвет выбран ✓");}).show());
        new AlertDialog.Builder(this).setTitle("Разделитель").setView(form).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(d,w)->{
            String s=label.getText().toString().trim();if(s.isEmpty())return;
            if(edit==null){Item i=new Item(UUID.randomUUID().toString(),s,"",0);i.kind="separator";i.archived=archived;i.color=chosen[0];items.add(i);}
            else{edit.title=s;edit.color=chosen[0];}
            save();showPage();
        }).show();
    }
    private void separatorActions(Item i){new AlertDialog.Builder(this).setTitle(i.title).setItems(new String[]{"Изменить","Удалить"},(d,w)->{if(w==0)showSeparatorDialog(i.archived,i);else{items.remove(i);save();showPage();}}).show();}
    private void calendarPage() {
        LinearLayout controls=new LinearLayout(this);controls.setGravity(Gravity.CENTER);
        Button prev=new Button(this),next=new Button(this);prev.setText("‹");next.setText("›");
        TextView month=text(new SimpleDateFormat("LLLL yyyy",new Locale("ru")).format(calendar.getTime()),16,primary,true);month.setGravity(Gravity.CENTER);
        controls.addView(prev);controls.addView(month,new LinearLayout.LayoutParams(0,dp(48),1));controls.addView(next);content.addView(controls);
        prev.setOnClickListener(v->{calendar.add(Calendar.MONTH,-1);selectedCalendarDay.setTimeInMillis(calendar.getTimeInMillis());showPage();});
        next.setOnClickListener(v->{calendar.add(Calendar.MONTH,1);selectedCalendarDay.setTimeInMillis(calendar.getTimeInMillis());showPage();});
        Calendar first=(Calendar)calendar.clone();first.set(Calendar.DAY_OF_MONTH,1);int offset=(first.get(Calendar.DAY_OF_WEEK)+5)%7;int days=first.getActualMaximum(Calendar.DAY_OF_MONTH);
        GridLayout grid=new GridLayout(this);grid.setColumnCount(7);String[] wd={"Пн","Вт","Ср","Чт","Пт","Сб","Вс"};
        for(String d:wd){TextView t=text(d,11,muted,true);t.setGravity(Gravity.CENTER);GridLayout.LayoutParams p=new GridLayout.LayoutParams();p.width=0;p.columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);grid.addView(t,p);}
        for(int x=0;x<offset;x++){TextView blank=text("",10,muted,false);GridLayout.LayoutParams p=new GridLayout.LayoutParams();p.width=0;p.columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);grid.addView(blank,p);}
        for(int day=1;day<=days;day++){final int n=day;Calendar date=(Calendar)calendar.clone();date.set(Calendar.DAY_OF_MONTH,day);
            boolean selected=date.get(Calendar.YEAR)==selectedCalendarDay.get(Calendar.YEAR)&&date.get(Calendar.MONTH)==selectedCalendarDay.get(Calendar.MONTH)&&date.get(Calendar.DAY_OF_MONTH)==selectedCalendarDay.get(Calendar.DAY_OF_MONTH);
            TextView cell=text(""+day,13,selected?Color.WHITE:primary,selected);cell.setGravity(Gravity.CENTER);cell.setPadding(0,dp(11),0,dp(11));cell.setBackground(round(selected?accent:surface,9));
            GridLayout.LayoutParams p=new GridLayout.LayoutParams();p.width=0;p.columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);p.setMargins(dp(2),dp(2),dp(2),dp(2));grid.addView(cell,p);
            cell.setOnClickListener(v->{selectedCalendarDay.setTimeInMillis(calendar.getTimeInMillis());selectedCalendarDay.set(Calendar.DAY_OF_MONTH,n);showPage();});
        }
        LinearLayout.LayoutParams gp=lp(-1,-2);gp.topMargin=dp(10);content.addView(grid,gp);
        TextView selectedLabel=text(new SimpleDateFormat("d MMMM yyyy",new Locale("ru")).format(selectedCalendarDay.getTime()),15,primary,true);LinearLayout.LayoutParams sl=lp(-1,-2);sl.topMargin=dp(16);content.addView(selectedLabel,sl);
        ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        boolean any=false;for(Item i:items)if(i.kind.equals("task")&&!i.archived&&i.completedAt==0){Calendar due=Calendar.getInstance();due.setTimeInMillis(i.time);boolean matches=due.get(Calendar.YEAR)==selectedCalendarDay.get(Calendar.YEAR)&&due.get(Calendar.MONTH)==selectedCalendarDay.get(Calendar.MONTH)&&due.get(Calendar.DAY_OF_MONTH)==selectedCalendarDay.get(Calendar.DAY_OF_MONTH);if(i.daily){Calendar dueDay=(Calendar)due.clone();dueDay.set(Calendar.HOUR_OF_DAY,0);dueDay.set(Calendar.MINUTE,0);dueDay.set(Calendar.SECOND,0);dueDay.set(Calendar.MILLISECOND,0);Calendar chosen=(Calendar)selectedCalendarDay.clone();chosen.set(Calendar.HOUR_OF_DAY,0);chosen.set(Calendar.MINUTE,0);chosen.set(Calendar.SECOND,0);chosen.set(Calendar.MILLISECOND,0);matches=!chosen.before(dueDay);}if(matches){addCard(list,i);any=true;}}
        if(!any)emptyState(list,"На эту дату дел пока нет");
    }
    private void settingsPage() {
        ScrollView scroll=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(1);scroll.addView(box);content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView h=text("Названия разделов",16,primary,true);box.addView(h);
        EditText main=field("Заголовок Текучки");main.setText(mainTitle);box.addView(main,lp(-1,dp(52)));
        EditText archive=field("Заголовок Архива");archive.setText(archiveTitle);box.addView(archive,lp(-1,dp(52)));
        Button save=new Button(this);save.setText("Сохранить названия");save.setAllCaps(false);box.addView(save,lp(-1,dp(50)));
        save.setOnClickListener(v->{mainTitle=main.getText().toString().trim();archiveTitle=archive.getText().toString().trim();if(mainTitle.isEmpty())mainTitle="Мои напоминания";if(archiveTitle.isEmpty())archiveTitle="Кладбище нерешённых дел";save();showPage();});
        TextView info=text("СиП · Потомыч и Сейчасыч\nВерсия 0.1.09",12,muted,false);LinearLayout.LayoutParams p=lp(-1,-2);p.topMargin=dp(24);box.addView(info,p);
    }
    private void emptyState(LinearLayout list,String message){TextView t=text(message,15,muted,false);t.setGravity(Gravity.CENTER);t.setPadding(0,dp(35),0,dp(35));list.addView(t,lp(-1,-2));}
    private EditText field(String hint){EditText e=new EditText(this);e.setHint(hint);e.setTextColor(primary);e.setHintTextColor(muted);e.setSingleLine(true);return e;}
    private void updateDate(Button b,Calendar c){b.setText("◷  "+formatDate(c.getTimeInMillis()));}
    private void createNotificationChannel(){if(Build.VERSION.SDK_INT>=26){NotificationChannel ch=new NotificationChannel(CHANNEL_ID,"Напоминания СиП",NotificationManager.IMPORTANCE_HIGH);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);}}
    private void requestNotificationPermission(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},REQUEST_NOTIFICATIONS);}
    private void askForExactAlarmAccessIfNeeded(){if(Build.VERSION.SDK_INT>=31){AlarmManager m=(AlarmManager)getSystemService(ALARM_SERVICE);if(!m.canScheduleExactAlarms())new AlertDialog.Builder(this).setTitle("Точные напоминания").setMessage("Разреши СиП точные будильники и напоминания, чтобы уведомления приходили вовремя.").setNegativeButton("Позже",null).setPositiveButton("Настройки",(d,w)->startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())))).show();}}
    private void schedule(Item i){if(i.kind.equals("separator")||i.archived||i.completedAt>0)return;long when=i.time;long now=System.currentTimeMillis();if(i.daily&&when<=now){Calendar next=Calendar.getInstance();next.setTimeInMillis(i.time);Calendar current=Calendar.getInstance();next.set(Calendar.YEAR,current.get(Calendar.YEAR));next.set(Calendar.MONTH,current.get(Calendar.MONTH));next.set(Calendar.DAY_OF_MONTH,current.get(Calendar.DAY_OF_MONTH));if(next.getTimeInMillis()<=now)next.add(Calendar.DAY_OF_MONTH,1);when=next.getTimeInMillis();}if(when<=now)return;AlarmManager m=(AlarmManager)getSystemService(ALARM_SERVICE);PendingIntent p=pending(i,PendingIntent.FLAG_UPDATE_CURRENT);if(Build.VERSION.SDK_INT>=31&&m.canScheduleExactAlarms())m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);}
    private void cancel(Item i){AlarmManager m=(AlarmManager)getSystemService(ALARM_SERVICE);PendingIntent p=pending(i,PendingIntent.FLAG_NO_CREATE);if(p!=null){m.cancel(p);p.cancel();}}
    private PendingIntent pending(Item i,int f){Intent in=new Intent(this,ReminderReceiver.class);in.putExtra("id",i.id);in.putExtra("title",i.title);in.putExtra("description",i.description);int flags=f;if(Build.VERSION.SDK_INT>=23)flags|=PendingIntent.FLAG_IMMUTABLE;return PendingIntent.getBroadcast(this,i.id.hashCode(),in,flags);}
    @Override protected void onResume(){super.onResume();if(items!=null)for(Item i:items)if(i.kind.equals("task")&&!i.archived&&i.completedAt==0)schedule(i);}
    private String dayKey(long t){return new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date(t));}
    private String formatDate(long t){return new SimpleDateFormat("d MMM, HH:mm",new Locale("ru")).format(new Date(t));}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
}
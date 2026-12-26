---
name: Android Compose Architecture (QIWAM)
description: معايير بناء تطبيق قِوام بـ Kotlin وJetpack Compose وRoom وDataStore وCameraX مع RTL عربي وإدارة حالة نظيفة
---
# مهارة هندسة أندرويد — قِوام

## الطبقات
- `core/design`: الألوان، الخطوط، المكوّنات المشتركة، الشعار. لا تعتمد على بيانات.
- `domain`: Kotlin خالص (بدون Android) — الحسابات، التخطيط الغذائي، التمارين، الإنجازات، توقع الوزن. قابل للاختبار بـ JUnit.
- `data`: Room (Entities/DAO/Database)، DataStore، المستودع `QiwamRepository`، البذور من `assets/data`، النسخ الاحتياطي.
- `ai`: عقود `FoodVisionEngine` / `PortionEstimator` / `NutritionAssistant` / `WorkoutAssistant` / `CoachRouter` / `ModelManager`. كلها محلية.
- `services`: خدمة عدّ الخطوات Foreground، جدولة التذكيرات AlarmManager، مستقبلات الإشعارات وإعادة الجدولة بعد الإقلاع.
- `reports`: مولّد PDF و`PdfDocument`، ومولّد بطاقات المشاركة عبر Canvas.
- `ui`: `QiwamViewModel` (حالة واحدة موحدة عبر StateFlow)، شاشات Compose، تنقّل `NavHost`.

## قواعد إلزامية
1. **RTL والعربية:** `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl)` + `Locale("ar")`. لا تكتب نصوصاً إنجليزية في الواجهة. استخدم `Arrangement` و`Alignment` المتوافقة مع RTL، واختبر `start/end` وليس `left/right`.
2. **الأرقام:** Western digits مع فواصل: `NumberFormat.getIntegerInstance(Locale.US)`. التواريخ: أسماء عربية يدوية (السبت..الجمعة، يناير..ديسمبر).
3. **الخيوط:** أي وصول Room/ملفات/ONNX/شبكة داخل `withContext(Dispatchers.IO)` أو Flow من Room. لا استدعاء حاجب في `composable`.
4. **ViewModels:** استخدم `AndroidViewModel`/`ViewModel` مع `viewModelScope`، حالة `StateFlow<UiState>` غير قابلة للتعديل من الخارج، وأحداث تُرجع `Result` أو تحدّث `message`.
5. **الكاميرا:** CameraX `PreviewView` + `ImageCapture`؛ `ProcessCameraProvider` يُفكّ في `DisposableEffect`؛ الصلاحية تُطلب بشرح ورفضها يعرض بديلاً (المعرض/الإدخال اليدوي).
6. **الذاكرة:** لا تحفظ `Context` في singleton (استخدم `applicationContext`)؛ استدعِ `bitmap.recycle()` حيث آمن؛ أغلق `OrtSession`/`OrtEnvironment` والـ `ImageProxy`؛ لا تجمع Flows في `Application` دون `SupervisorJob`.
7. **الجداول والرسوم:** استخدم Canvas مخصص (RingChart، LineChart، BarChart) بدلاً من مكتبات خارجية ثقيلة، مع دعم RTL ووضع ليلي.
8. **الاختبارات:** منطق الحسابات في `domain` يُختبر في `app/src/test`. شغّل `.\gradlew.bat testDebugUnitTest assembleDebug` قبل كل تسليم.

## أنماط كود مفضلة
```kotlin
// حالة شاشة
sealed interface LoadState<out T> { data object Loading : LoadState<Nothing>; data class Ready<T>(val data: T) : LoadState<T>; data class Error(val message: String) : LoadState<Nothing> }
```
- composables صغيرة (< 120 سطراً) مع `Modifier` كأول معامل اختياري.
- أسماء الحقول الإنجليزية في الكود، والنصوص العربية في `strings` أو ثوابت عربية واضحة.
- لا TODO لميزة مطلوبة. أي قيد بيئي (مثل غياب Play Services) يُعالج بمسار بديل ظاهر للمستخدم.

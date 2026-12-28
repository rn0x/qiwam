# QIWAM release rules
#
# مهم (إصلاح انهيار الإصدار 1.0.0): التطبيق يستخدم Gson (انعكاس Reflection) لقراءة/كتابة JSON
# في خطط التمرين، الخطة الغذائية، مسودة الإعداد، كتالوج التدريب، النسخ الاحتياطي، قاعدة الغذاء،
# التقسيم، ومعرفة المدرب. بدون إبقاء هذه الكلاسات وحقولها وأسمائها، يقوم R8 بدمجها/إعادة تسمية
# حقولها وتقليم توقيعاتها العامة، فيُرجع Gson عناصر LinkedTreeMap بدل الكلاسات الحقيقية
# ويظهر java.lang.ClassCastException في شاشة الرئيسية (HomeScreen.kt:430) في APK الإصدار.

# الحفاظ على التوقيعات العامة والتعليقات التوضيحية (يحتاجها Gson وTypeToken)
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,AnnotationDefault,Exceptions

# ---- كلاسات JSON (Gson) — إبقاء الأسماء والحقول والمنشئات دون تقليم أو إعادة تسمية ----
-keep class me.rn0x.qiwam.domain.model.** { *; }
-keep class me.rn0x.qiwam.domain.nutrition.** { *; }
-keep class me.rn0x.qiwam.domain.onboarding.** { *; }
-keep class me.rn0x.qiwam.domain.training.** { *; }
-keep class me.rn0x.qiwam.data.training.** { *; }
-keep class me.rn0x.qiwam.data.backup.** { *; }
-keep class me.rn0x.qiwam.data.nutrition.** { *; }

# قاعدة الغذاء (NutritionDb) وتصنيفات التقسيم (SegClasses)
-keep class me.rn0x.qiwam.domain.ai.NutritionFood { *; }
-keep class me.rn0x.qiwam.domain.ai.NutritionFacts { *; }
-keep class me.rn0x.qiwam.domain.ai.FoodMatch { *; }
-keep class me.rn0x.qiwam.domain.ai.NutritionDb$* { *; }
-keep class me.rn0x.qiwam.domain.ai.SegClassInfo { *; }
-keep class me.rn0x.qiwam.domain.ai.SegClasses$* { *; }

# قاعدة معرفة المدرب وذاكرة تصحيحات التحليل
-keep class me.rn0x.qiwam.ai.KnowledgeEntry { *; }
-keep class me.rn0x.qiwam.ai.KnowledgeBase$* { *; }
-keep class me.rn0x.qiwam.ai.CorrectionStore { *; }
-keep class me.rn0x.qiwam.ai.CorrectionStore$* { *; }

# أي كلاس فرعي من TypeToken (Gson) يبقى مع توقيعه العام
-keep,allowobfuscation class * extends com.google.gson.reflect.TypeToken

# ---- الطبقات المحلية والجسور الأصلية ----
-keep class me.rn0x.qiwam.data.local.** { *; }
-keep class me.rn0x.qiwam.domain.nutrition.MealTablesData { *; }
-keep class me.rn0x.qiwam.domain.nutrition.MealGoal { *; }
-keep class me.rn0x.qiwam.domain.nutrition.MealTableCell { *; }
-keep class me.rn0x.qiwam.domain.nutrition.MealTarget { *; }
-keep class me.rn0x.qiwam.domain.nutrition.MealTableVariation { *; }
-keep class me.rn0x.qiwam.domain.nutrition.MealTableMeal { *; }
-keep class me.rn0x.qiwam.domain.nutrition.MealTableIngredient { *; }
-keep class me.rn0x.qiwam.domain.nutrition.MealNutrition { *; }
-keep class me.rn0x.qiwam.ai.VlmBridge { *; }
-keep class me.rn0x.qiwam.ai.WhisperBridge { *; }
-keep class com.google.gson.** { *; }
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
-keep class androidx.health.connect.client.** { *; }

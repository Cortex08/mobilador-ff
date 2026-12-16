# Regras de ofuscação/minificação do MOBILADOR FF.
# Mantidas mínimas: nada aqui deve ocultar o processo do app nem interferir
# com diagnóstico (proibido pela Seção 15 do escopo).

-keepattributes *Annotation*
-keep class com.mobilador.ff.data.local.entity.** { *; }

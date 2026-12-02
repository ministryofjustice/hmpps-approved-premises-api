# How to Define an API

this page provides a single point of reference for standards used when building APIs

## Model Naming

* Suffix all models with `Dto`
* If the model represents the root of a Request or Response, suffix with `RequestDto` or `ResponseDto`
* Never return native types directly like `List<*>`. Instead, wrap them a custom response type to support future extensibility

## Enumerations

Use the following established pattern:

```
enum class ExampleStatus(@get:JsonValue val value: String) {
    OPEN("open"),
    CLOSED("closed"),
    ;
    
    companion object {
        @JvmStatic
        @JsonCreator
        fun forValue(value: String) = entries.first { it.value == value }
    }
}
```

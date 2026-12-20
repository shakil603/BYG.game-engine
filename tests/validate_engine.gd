# Host-only integration test. Never bundled as a project or game in the APK.
extends SceneTree

func _initialize() -> void:
    call_deferred("_validate")

func _validate() -> void:
    for type_name in ["Node2D", "Node3D", "RigidBody2D", "RigidBody3D", "AnimationPlayer", "Skeleton3D", "NavigationRegion3D", "TileMapLayer", "GDScript", "Shader", "GLTFDocument"]:
        if not ClassDB.class_exists(type_name):
            push_error("Missing native engine class: " + type_name)
            quit(2)
            return
    var packed = load("res://scenes/Main.tscn") as PackedScene
    if packed == null:
        push_error("Generated native scene is not a PackedScene")
        quit(3)
        return
    var instance = packed.instantiate()
    if not (instance is Node2D or instance is Node3D) or instance.get_child_count() != 0:
        push_error("New project is not an empty 2D/3D root")
        quit(4)
        return
    if ProjectSettings.get_setting("rendering/renderer/rendering_method") != "gl_compatibility":
        push_error("Compatibility renderer is not selected")
        quit(5)
        return
    if ProjectSettings.get_setting("application/boot_splash/show_image") != false:
        push_error("Unexpected mandatory splash")
        quit(6)
        return
    var custom_theme = load(OS.get_environment("BYG_TEST_THEME_PATH")) as Theme
    if custom_theme == null or not custom_theme.has_color("axis_x_color", "Editor"):
        push_error("Native grayscale theme overlay is missing")
        quit(9)
        return
    instance.free()
    print("BYG_NATIVE_ENGINE_OK ", packed.get_path(), " | native 2D/3D, script, physics, animation, GLTF, empty scene and monochrome theme")
    quit(0)

extends SceneTree
func _initialize():
    var make=OS.get_cmdline_user_args().has("make")
    if make:
        var node=Node3D.new()
        node.name="Main"
        var packed=PackedScene.new()
        if packed.pack(node)!=OK:
            quit(1)
            return
        for name in ["scene.tscn","scene.scn"]:
            if ResourceSaver.save(packed,"res://"+name)!=OK:
                quit(1)
                return
        node.free()
        var material=StandardMaterial3D.new()
        material.albedo_color=Color(0.25,0.5,0.75)
        for name in ["material.tres","material.res"]:
            if ResourceSaver.save(material,"res://"+name)!=OK:
                quit(1)
                return
        var script=FileAccess.open("res://logic.gd",FileAccess.WRITE)
        script.store_string("extends Node3D\nfunc brand():\n\treturn \"BYG\"\n")
        script.close()
        var shader=FileAccess.open("res://surface.gdshader",FileAccess.WRITE)
        shader.store_string("shader_type spatial;\nvoid fragment() { ALBEDO = vec3(1.0); }\n")
        shader.close()
    else:
        for name in ["scene.tscn","scene.scn","material.tres","material.res","logic.gd","surface.gdshader"]:
            var value=ResourceLoader.load("res://"+name)
            if value==null:
                push_error("Native format load failed: "+name)
                quit(1)
                return
            print("BYG_NATIVE_FORMAT_OK ",name)
        print("BYG_NATIVE_FORMAT_ROUNDTRIP_OK")
    quit(0)

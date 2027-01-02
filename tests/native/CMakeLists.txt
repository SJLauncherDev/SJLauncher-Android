cmake_minimum_required(VERSION 3.22)
project(sjhe_native_tests LANGUAGES CXX)

enable_testing()
set(SJHE_ROOT "${CMAKE_CURRENT_LIST_DIR}/../../app/src/main/jni")

add_executable(sjhe_native_tests
    sjhe_native_tests.cpp
    sjexec_test_stub.cpp
    "${SJHE_ROOT}/sjhe/core/src/sjhe_core.cpp"
    "${SJHE_ROOT}/sjhe/host/src/sjhe_host.cpp"
    "${SJHE_ROOT}/sjhe/coordinator/src/sjhe_coordinator.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_renderer.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_egl.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_transform.cpp"
    "${SJHE_ROOT}/sjhe/platform/src/sjhe_platform.cpp"
    "${SJHE_ROOT}/sjhe/exec/src/sjhe_exec.cpp"
    "${SJHE_ROOT}/sjhe/resource/src/sjhe_resource.cpp"
    "${SJHE_ROOT}/sjhe/compat/src/sjhe_compat.cpp"
    "${SJHE_ROOT}/sjhe/runtime/src/sjhe_runtime.cpp"
)
target_include_directories(sjhe_native_tests PRIVATE
    "${SJHE_ROOT}/sjhe/core/include" "${SJHE_ROOT}/sjhe/host/include"
    "${SJHE_ROOT}/sjhe/coordinator/include" "${SJHE_ROOT}/sjhe/renderer/include"
    "${SJHE_ROOT}/sjhe/platform/include" "${SJHE_ROOT}/sjhe/exec/include"
    "${SJHE_ROOT}/sjhe/resource/include" "${SJHE_ROOT}/sjhe/compat/include"
    "${SJHE_ROOT}/sjhe/runtime/include" "${SJHE_ROOT}/sjexec/include"
)
target_compile_features(sjhe_native_tests PRIVATE cxx_std_17)
target_compile_options(sjhe_native_tests PRIVATE -Wall -Wextra -Werror)
add_test(NAME sjhe_native_tests COMMAND sjhe_native_tests)

add_executable(sjhe_scene_tests
    sjhe_scene_tests.cpp
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_egl.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_transform.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_scene.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_mesh.cpp"
)
target_include_directories(sjhe_scene_tests PRIVATE "${SJHE_ROOT}/sjhe/renderer/include")
target_compile_features(sjhe_scene_tests PRIVATE cxx_std_17)
target_compile_options(sjhe_scene_tests PRIVATE -Wall -Wextra -Werror)
add_test(NAME sjhe_scene_tests COMMAND sjhe_scene_tests)

add_executable(sjhe_mesh_tests
    sjhe_mesh_tests.cpp
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_egl.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_mesh.cpp"
)
target_include_directories(sjhe_mesh_tests PRIVATE "${SJHE_ROOT}/sjhe/renderer/include")
target_compile_features(sjhe_mesh_tests PRIVATE cxx_std_17)
target_compile_options(sjhe_mesh_tests PRIVATE -Wall -Wextra -Werror)
add_test(NAME sjhe_mesh_tests COMMAND sjhe_mesh_tests)

add_executable(sjhe_camera_scene_material_tests
    sjhe_camera_scene_material_tests.cpp
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_egl.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_transform.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_scene.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_camera_controller.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_scene_graph.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_material.cpp"
)
target_include_directories(sjhe_camera_scene_material_tests PRIVATE "${SJHE_ROOT}/sjhe/renderer/include")
target_compile_features(sjhe_camera_scene_material_tests PRIVATE cxx_std_17)
target_compile_options(sjhe_camera_scene_material_tests PRIVATE -Wall -Wextra -Werror)
add_test(NAME sjhe_camera_scene_material_tests COMMAND sjhe_camera_scene_material_tests)

add_executable(sjhe_lighting_shader_queue_tests
    sjhe_lighting_shader_queue_tests.cpp
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_egl.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_lighting.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_shader_pipeline.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_render_queue.cpp"
)
target_include_directories(sjhe_lighting_shader_queue_tests PRIVATE "${SJHE_ROOT}/sjhe/renderer/include")
target_compile_features(sjhe_lighting_shader_queue_tests PRIVATE cxx_std_17)
target_compile_options(sjhe_lighting_shader_queue_tests PRIVATE -Wall -Wextra -Werror)
add_test(NAME sjhe_lighting_shader_queue_tests COMMAND sjhe_lighting_shader_queue_tests)

add_executable(sjhe_render_executor_frustum_chunk_tests
    sjhe_render_executor_frustum_chunk_tests.cpp
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_render_queue.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_render_executor.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_frustum.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_chunk_renderer.cpp"
)
target_include_directories(sjhe_render_executor_frustum_chunk_tests PRIVATE "${SJHE_ROOT}/sjhe/renderer/include")
target_compile_features(sjhe_render_executor_frustum_chunk_tests PRIVATE cxx_std_17)
target_compile_options(sjhe_render_executor_frustum_chunk_tests PRIVATE -Wall -Wextra -Werror)
add_test(NAME sjhe_render_executor_frustum_chunk_tests COMMAND sjhe_render_executor_frustum_chunk_tests)

add_executable(sjhe_chunk_mesh_cache_world_tests
    sjhe_chunk_mesh_cache_world_tests.cpp
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_chunk_mesh.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_chunk_mesh_cache.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_world_render_pipeline.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_render_queue.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_render_executor.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_frustum.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_chunk_renderer.cpp"
)
target_include_directories(sjhe_chunk_mesh_cache_world_tests PRIVATE "${SJHE_ROOT}/sjhe/renderer/include")
target_compile_features(sjhe_chunk_mesh_cache_world_tests PRIVATE cxx_std_17)
target_compile_options(sjhe_chunk_mesh_cache_world_tests PRIVATE -Wall -Wextra -Werror)
add_test(NAME sjhe_chunk_mesh_cache_world_tests COMMAND sjhe_chunk_mesh_cache_world_tests)

add_executable(sjhe_greedy_meshing_tests
    sjhe_greedy_meshing_tests.cpp
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_chunk_mesh.cpp"
)
target_include_directories(sjhe_greedy_meshing_tests PRIVATE "${SJHE_ROOT}/sjhe/renderer/include")
target_compile_features(sjhe_greedy_meshing_tests PRIVATE cxx_std_17)
target_compile_options(sjhe_greedy_meshing_tests PRIVATE -Wall -Wextra -Werror)
add_test(NAME sjhe_greedy_meshing_tests COMMAND sjhe_greedy_meshing_tests)

add_executable(sjhe_chunk_mesh_rebuild_scheduler_tests
    sjhe_chunk_mesh_rebuild_scheduler_tests.cpp
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_chunk_mesh_rebuild_scheduler.cpp"
)
target_include_directories(sjhe_chunk_mesh_rebuild_scheduler_tests PRIVATE "${SJHE_ROOT}/sjhe/renderer/include")
target_compile_features(sjhe_chunk_mesh_rebuild_scheduler_tests PRIVATE cxx_std_17)
target_compile_options(sjhe_chunk_mesh_rebuild_scheduler_tests PRIVATE -Wall -Wextra -Werror)
add_test(NAME sjhe_chunk_mesh_rebuild_scheduler_tests COMMAND sjhe_chunk_mesh_rebuild_scheduler_tests)

add_executable(sjhe_chunk_dirty_tracker_tests
    sjhe_chunk_dirty_tracker_tests.cpp
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_chunk_dirty_tracker.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_chunk_mesh_rebuild_scheduler.cpp"
    "${SJHE_ROOT}/sjhe/renderer/src/sjhe_chunk_mesh_cache.cpp"
)
target_include_directories(sjhe_chunk_dirty_tracker_tests PRIVATE "${SJHE_ROOT}/sjhe/renderer/include")
target_compile_features(sjhe_chunk_dirty_tracker_tests PRIVATE cxx_std_17)
target_compile_options(sjhe_chunk_dirty_tracker_tests PRIVATE -Wall -Wextra -Werror)
add_test(NAME sjhe_chunk_dirty_tracker_tests COMMAND sjhe_chunk_dirty_tracker_tests)

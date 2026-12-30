// Уменьшает снимок до отправки, чтобы он быстро ушёл по мобильной сети.
// Если браузер не справился, отправляется исходный файл.
document.querySelectorAll('input[data-shrink]').forEach(input => {
    input.addEventListener('change', async () => {
        const file = input.files[0];
        if (!file || file.size < 1_000_000) return;
        const button = input.form.querySelector('button');
        button.disabled = true;
        try {
            const image = await createImageBitmap(file);
            const scale = Math.min(1, 1600 / Math.max(image.width, image.height));
            const canvas = document.createElement('canvas');
            canvas.width = Math.round(image.width * scale);
            canvas.height = Math.round(image.height * scale);
            canvas.getContext('2d').drawImage(image, 0, 0, canvas.width, canvas.height);
            const blob = await new Promise(done => canvas.toBlob(done, 'image/jpeg', 0.85));
            if (!blob) return;
            const files = new DataTransfer();
            files.items.add(new File([blob], 'photo.jpg', {type: 'image/jpeg'}));
            input.files = files.files;
        } catch (e) {
            console.warn('Фото отправится без сжатия', e);
        } finally {
            button.disabled = false;
        }
    });
});

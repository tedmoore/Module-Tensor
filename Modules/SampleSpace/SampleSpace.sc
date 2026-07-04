SampleSpace : MT_Module {

	var synth, buf, lookup_buf, cb;

	*initClass {
		StartUp.defer{
			SynthDef(\CM_SampleSpace,{
				arg outbus, n_cols, n_rows, buf_, lookup_buf_, gate = 1, pauseGate = 1, control_bus;
				var i_, start, num, changed, trig, pan, phs, sig, grain_sig, center, dur_sec;
				var x,y,tgrains,rate,overlap, vol;
				//0  1  2        3     4        5
				# x, y, tgrains, rate, overlap, vol = In.kr(control_bus,6);

				x = (x * n_cols).floor;
				y = (y * n_rows).floor;

				i_ = (y * n_cols) + x;

				# start, num = BufRd.kr(2,lookup_buf_,i_,0,1);

				changed = Changed.kr(x) + Changed.kr(y);
				dur_sec = min((num / BufSampleRate.kr(buf_)) * rate.reciprocal,0.5);
				trig = Impulse.kr(Sanitize.kr(dur_sec.reciprocal) * overlap);
				pan = TRand.kr(-1.0,1.0,changed);

				center = (start + (num/2)) / BufSampleRate.kr(buf_);
				grain_sig = TGrains2.ar(2,trig,buf_,BufRateScale.kr(buf_) * rate,center,dur_sec,pan,0.1,0.03,0.03);
				phs = Phasor.ar(0,rate,0,num);
				sig = BufRd.ar(1,buf_,[phs,(phs+(num*0.5)) % num] + start,1,4);
				sig = Mix(Pan2.ar(sig,TRand.kr(-1.0,1.0,changed).lag(0.03),0.5));

				sig = Select.ar(tgrains,[sig,grain_sig]);

				sig = sig * vol.dbamp;

				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate:gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate:pauseGate,doneAction:1);

				Out.ar(outbus,sig);
			}).add
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;
		var folders;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,6);

		synth = Synth(\CM_SampleSpace,[
			\outbus,outBus_,
			\control_bus,cb,
			\buf_,buf,
			\lookup_buf_,lookup_buf
		],target);

		folders = PathName(File.realpath(SampleSpace.class.filenameSymbol).dirname).folders;

		MT_PopUpMenu(
			this,
			identifier: \folders,
			items: folders.collect{
				arg pn;
				var folder_name = pn.folderName;
				folder_name.postln;
				folder_name;
			},
			action: {
				arg pum_;
				this.loadFolder(target.server,folders[pum_.value]);
			}
		);

		this.addSlider(
			label: \x,
			controlSpec: nil.asSpec,
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \y,
			controlSpec: nil.asSpec,
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \rate,
			controlSpec: ControlSpec(0.25,4,\exp),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		MT_Toggle(
			parent: this,
			identifier: \phasorOrGrains,
			states: [["phasor"],["tgrains"]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		this.addSlider(
			label: \overlap,
			controlSpec: ControlSpec(1,4),
			action: nil,
			initVal: 2,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		this.addSlider(
			label: \vol,
			controlSpec: ControlSpec(-12,12),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(5),synth)
		);

		this.finishGUI;

		saveItems[\folders].valueAction_(0,StateSaver.systemLoad);

		action.value(this);
	}

	loadFolder {
		arg server, folder, action;
		// folder.postln;
		Routine{
			var lookup_path = folder.fullPath+/+"idx_loc.csv";
			var lookup_csv = CSVFileReader.read(lookup_path).collect({
				arg arr;
				arr = arr.collect({
					arg val;
					if((val == "nil") || val.isNil,{
						val = 0.asFloat
					},{
						val = val.asFloat;
					});
					val;
				});
				if(arr.size == 1,{
					arr = [arr[0],0.asFloat];
				});
				arr;
			}).flatten;

			var cols_rows = CSVFileReader.readInterpret(folder.fullPath+/+"cols_rows.csv");

			buf = Buffer.read(server,folder.fullPath+/+"01_buffer.wav").normalize;
			lookup_buf = Buffer.loadCollection(server,lookup_csv,2);

			server.sync;

			synth !? (_.set(\n_cols,cols_rows[0][0],\n_rows,cols_rows[1][0],\buf_,buf,\lookup_buf_,lookup_buf));

			server.sync;

			action.value(this);
		}.play;
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		win.close;
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
